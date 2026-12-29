package com.github.appreciated.vortex_crud.demo.devplatform;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.UsersRecord;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.RepositoryRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.UserSshKeyRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitSshServerService;
import org.apache.sshd.common.config.keys.PublicKeyEntry;
import org.jooq.DSLContext;
import org.jooq.TableRecord;
import org.jooq.TableField;
import org.jooq.impl.TableImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.time.LocalDateTime;
import java.util.List;

import static com.github.appreciated.vortex_crud.demo.devplatform.GitSshRoundtripIntegrationTest.*;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

/** The sample repository is public and belongs to Max. Erika is a developer without a role in it. */
@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GitSshAccessTest {

    private static final int ERIKA = 2;

    @TempDir(cleanup = CleanupMode.NEVER)
    private Path directory;

    @Autowired
    private DSLContext dsl;

    @Autowired
    private GitSshServerService server;

    @Autowired
    private VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>> configService;

    private String ssh;
    private String url;
    private String publicKey;
    private int pushes;

    @BeforeEach
    void startServerWithKeyOfErika() throws Exception {
        new GitService(directory.resolve("repositories")).initBareRepository(1);
        server.start(0, directory.resolve("repositories"), directory.resolve("hostkey.ser"));
        url = "ssh://git@127.0.0.1:" + server.getBoundPort() + "/demo-repo";
        KeyPair key = generateRsaKeyPair();
        ssh = buildGitSshCommand(writePkcs8PrivateKey(directory.resolve("id_rsa"), key));
        publicKey = PublicKeyEntry.toString(key.getPublic());
        dsl.insertInto(USER_SSH_KEY).set(USER_SSH_KEY.USER_ID, ERIKA).set(USER_SSH_KEY.TITLE, "Test").set(USER_SSH_KEY.PUBLIC_KEY, publicKey).execute();
    }

    @AfterEach
    void stopServerAndRestoreErika() {
        server.stop();
        SecurityContextHolder.clearContext();
        dsl.deleteFrom(USER_SSH_KEY).where(USER_SSH_KEY.PUBLIC_KEY.eq(publicKey)).execute();
        dsl.deleteFrom(REPOSITORY_COLLABORATOR).where(REPOSITORY_COLLABORATOR.USER_ID.eq(ERIKA)).execute();
        dsl.update(USERS).setNull(USERS.EXTERNAL_ID).setNull(USERS.EXTERNAL_ROLES).setNull(USERS.LAST_SIGN_IN_AT).set(USERS.DISABLED, false).where(USERS.ID.eq(ERIKA)).execute();
    }

    @Test
    void onlyCollaboratorsWithWriteAccessCanPush() throws Exception {
        assertTrue(canClone());
        assertFalse(canPush());

        dsl.insertInto(REPOSITORY_COLLABORATOR).set(REPOSITORY_COLLABORATOR.REPOSITORY_ID, 1).set(REPOSITORY_COLLABORATOR.USER_ID, ERIKA)
                .set(REPOSITORY_COLLABORATOR.PERMISSION, "read").execute();
        assertFalse(canPush());
        dsl.update(REPOSITORY_COLLABORATOR).set(REPOSITORY_COLLABORATOR.PERMISSION, "write").where(REPOSITORY_COLLABORATOR.USER_ID.eq(ERIKA)).execute();
        assertTrue(canPush());
    }

    @Test
    void ownersAndAdministratorsCanPush() throws Exception {
        dsl.update(USER_SSH_KEY).set(USER_SSH_KEY.USER_ID, 1).where(USER_SSH_KEY.PUBLIC_KEY.eq(publicKey)).execute();
        assertTrue(canPush());

        dsl.update(USER_SSH_KEY).set(USER_SSH_KEY.USER_ID, ERIKA).where(USER_SSH_KEY.PUBLIC_KEY.eq(publicKey)).execute();
        dsl.update(USERS).set(USERS.EXTERNAL_ROLES, "viewer,admin").where(USERS.ID.eq(ERIKA)).execute();
        assertTrue(canPush());
    }

    @Test
    @SuppressWarnings("unchecked")
    void renamedRepositoriesKeepTheirFiles() throws Exception {
        assertTrue(canClone());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("max@mustermann.de", null, List.of()));
        var repositories = (VortexCrudDataStore<TableField<?, ?>, RepositoryRecord>) (VortexCrudDataStore<?, ?>)
                configService.configuration().routes().get("repositories").dataStoreInstance();
        RepositoryRecord repository = repositories.getRecordById(1);
        repository.setSlug("renamed");
        repositories.updateRecordById(repository);
        assertFalse(canClone());
        url = url.replace("demo-repo", "renamed");
        assertTrue(canClone());
        repository.setSlug("demo-repo");
        repositories.updateRecordById(repository);
    }

    @Test
    void keysOfExternalUsersNeedARecentSignIn() throws Exception {
        dsl.update(USERS).set(USERS.EXTERNAL_ID, "42").set(USERS.LAST_SIGN_IN_AT, LocalDateTime.now().minusDays(29)).where(USERS.ID.eq(ERIKA)).execute();
        assertTrue(canClone());
        dsl.update(USERS).set(USERS.LAST_SIGN_IN_AT, LocalDateTime.now().minusDays(31)).where(USERS.ID.eq(ERIKA)).execute();
        assertFalse(canClone());
    }

    @Test
    void keysOfDisabledUsersAreRejected() throws Exception {
        assertTrue(canClone());
        dsl.update(USERS).set(USERS.DISABLED, true).where(USERS.ID.eq(ERIKA)).execute();
        assertFalse(canClone());
    }

    @Test
    @SuppressWarnings("unchecked")
    void nobodyCanDisableTheirOwnAccount() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("max@mustermann.de", null, List.of()));
        var users = (VortexCrudDataStore<TableField<?, ?>, UsersRecord>) (VortexCrudDataStore<?, ?>)
                configService.configuration().routes().get("users").dataStoreInstance();
        for (UsersRecord user : List.of(users.getRecordById(1), users.getRecordById(ERIKA))) {
            user.setDisabled(true);
            if (user.getId() == ERIKA) {
                users.updateRecordById(user);
            } else {
                assertThrows(HookValidationException.class, () -> users.updateRecordById(user));
            }
        }
        assertEquals(List.of(ERIKA), dsl.select(USERS.ID).from(USERS).where(USERS.DISABLED).fetch(USERS.ID));
    }

    @Test
    @SuppressWarnings("unchecked")
    void administratorsOnlyManageTheirOwnKeys() {
        dsl.update(USERS).set(USERS.EXTERNAL_ROLES, "admin").where(USERS.ID.eq(ERIKA)).execute();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("erika@musterfrau.de", null, List.of()));
        var keys = (VortexCrudDataStore<TableField<?, ?>, UserSshKeyRecord>) (VortexCrudDataStore<?, ?>)
                configService.configuration().routes().get("ssh-keys").dataStoreInstance();
        assertEquals(List.of(ERIKA), keys.getRecordsFromTable(0, 10).stream().map(UserSshKeyRecord::getUserId).toList());

        UserSshKeyRecord key = keys.newInstance();
        key.setUserId(1);
        key.setTitle("Second");
        key.setPublicKey(publicKey);
        keys.insertRecord(key);
        assertEquals(ERIKA, key.getUserId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void acceptsEd25519KeysAndShowsTheirUsualFingerprint() throws Exception {
        Path file = directory.resolve("id_ed25519");
        assertEquals(0, new ProcessBuilder("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", file.toString()).start().waitFor());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("erika@musterfrau.de", null, List.of()));
        var keys = (VortexCrudDataStore<TableField<?, ?>, UserSshKeyRecord>) (VortexCrudDataStore<?, ?>)
                configService.configuration().routes().get("ssh-keys").dataStoreInstance();
        UserSshKeyRecord key = keys.newInstance();
        key.setTitle("Laptop");
        key.setPublicKey(Files.readString(directory.resolve("id_ed25519.pub")));
        keys.insertRecord(key);

        ssh = buildGitSshCommand(file);
        assertTrue(canClone());
        String usual = new String(new ProcessBuilder("ssh-keygen", "-lf", file.toString()).start().getInputStream().readAllBytes());
        assertTrue(usual.contains(key.getFingerprint()), usual);

        key.setPublicKey("ssh-ed25519 not-a-key");
        assertThrows(HookValidationException.class, () -> keys.updateRecordById(key));
        keys.deleteRecordById(key.getId());
    }

    private boolean canClone() throws Exception {
        return runGit(directory, ssh, "ls-remote", url).exitCode() == 0;
    }

    private boolean canPush() throws Exception {
        Path work = directory.resolve("push-" + pushes++);
        assertEquals(0, runGit(directory, ssh, "init", work.toString()).exitCode());
        assertEquals(0, runGit(work, ssh, "-c", "user.name=Test", "-c", "user.email=test@example.com", "commit", "--allow-empty", "-m", "Test").exitCode());
        ProcessResult push = runGit(work, ssh, "push", url, "HEAD:refs/heads/" + work.getFileName());
        assertTrue(push.exitCode() == 0 || push.output().contains("No permission to push") || push.output().contains("Could not read from remote"), push.output());
        return push.exitCode() == 0;
    }
}
