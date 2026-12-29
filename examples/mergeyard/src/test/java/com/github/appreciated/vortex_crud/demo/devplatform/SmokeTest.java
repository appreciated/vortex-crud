package com.github.appreciated.vortex_crud.demo.devplatform;

import java.util.Set;
import java.util.Locale;
import java.io.IOException;
import com.github.appreciated.vortex_crud.ui_test_base.SourceTexts;
import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.io.CleanupMode;
import java.nio.file.Path;
import java.nio.file.Files;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.ListRoute;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.route.list.GenericEntityGrid;
import com.vaadin.flow.data.provider.Query;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationConsistencyValidator;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationI18nValidator;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitSshServerService;
import org.apache.sshd.common.config.keys.PublicKeyEntry;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.REPOSITORY;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.USER_SSH_KEY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class SmokeTest {

    @Autowired
    private VortexCrudConfigService<?, ?, ?> configService;

    @Autowired
    private ConfigurationConsistencyValidator consistencyValidator;

    @Autowired
    private ConfigurationFieldValidator fieldValidator;

    @Autowired
    private ConfigurationI18nValidator i18nValidator;

    @Autowired
    private GitSshServerService gitSshServerService;

    @Autowired
    private DSLContext dsl;

    @Test
    void repositoryReleaseListsAreScoped(@Autowired VortexCrudContext<?, ?, ?> context) {
        var routes = configService.configuration().routes();
        assertTrue(routes.get("releases").hiddenInMenu());
        assertFalse(routes.get("settings").hiddenInMenu());
        for (int id : List.of(1, 2)) {
            var resolver = new VortexCrudPathToRouteResolver("repositories/" + id + "/releases",
                    routes, context.dataStoreUtil());
            var route = (ListRoute<?, ?, ?>) resolver.getCurrentRoute();
            var provider = new GenericEntityGrid<>(resolver, route, context).getDataProvider();
            int expected = id == 1 ? 2 : 1;
            assertEquals(expected, provider.size(new Query<>()));
            assertEquals(expected, provider.fetch(new Query<>()).count());
        }
    }

    @Test
    void contextLoads() {
    }

    @Test
    void configurationIsValid() {
        Application<?, ?, ?> app = configService.configuration();
        consistencyValidator.validate(app);
        List<String> fieldErrors = fieldValidator.validateAndCollectErrors(app);
        assertTrue(fieldErrors.isEmpty(), "Field validation errors:\n - " + String.join("\n - ", fieldErrors));
        List<String> missingTexts = i18nValidator.validateAndCollectErrors(app);
        assertTrue(missingTexts.isEmpty(), "Missing texts:\n - " + String.join("\n - ", missingTexts));
    }

    @Test
    void gitSshServerAuthorizesRegisteredUserSshKeys() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair registeredPair = kpg.generateKeyPair();
        KeyPair unknownPair = kpg.generateKeyPair();

        assertTrue(gitSshServerService.findKeyOwner(registeredPair.getPublic()).isEmpty());
        assertTrue(gitSshServerService.findKeyOwner(unknownPair.getPublic()).isEmpty());

        String openSshPublicKey = PublicKeyEntry.toString(registeredPair.getPublic());
        var record = dsl.newRecord(USER_SSH_KEY);
        record.setUserId(1);
        record.setTitle("Integration Test Key");
        record.setPublicKey(openSshPublicKey);
        record.store();

        assertTrue(gitSshServerService.findKeyOwner(registeredPair.getPublic()).isPresent());
        assertTrue(gitSshServerService.findKeyOwner(unknownPair.getPublic()).isEmpty());
    }

    @Test
    void privateRepositoriesCanOnlyBeClonedByTheirPeople(@TempDir(cleanup = CleanupMode.NEVER) Path directory) throws Exception {
        Path repositories = Files.createDirectories(directory.resolve("repositories"));
        for (String slug : List.of("demo-repo", "data-pipeline")) {
            new GitService(repositories).initBareRepository(dsl.fetchValue(REPOSITORY.ID, REPOSITORY.SLUG.eq(slug)));
        }
        String owner = registerSshKey(1, directory.resolve("owner"));
        String stranger = registerSshKey(3, directory.resolve("stranger"));
        gitSshServerService.start(0, repositories, directory.resolve("hostkey.ser"));
        try {
            assertEquals(0, listRemote(directory, stranger, "demo-repo"));
            assertEquals(0, listRemote(directory, owner, "data-pipeline"));
            assertNotEquals(0, listRemote(directory, stranger, "data-pipeline"));
            assertNotEquals(0, listRemote(directory, stranger, "demo-repo/../data-pipeline"));
        } finally {
            gitSshServerService.stop();
        }
    }

    private String registerSshKey(int userId, Path file) throws Exception {
        KeyPair pair = GitSshRoundtripIntegrationTest.generateRsaKeyPair();
        dsl.insertInto(USER_SSH_KEY).set(USER_SSH_KEY.USER_ID, userId).set(USER_SSH_KEY.TITLE, "Test")
                .set(USER_SSH_KEY.PUBLIC_KEY, PublicKeyEntry.toString(pair.getPublic())).execute();
        return GitSshRoundtripIntegrationTest.buildGitSshCommand(GitSshRoundtripIntegrationTest.writePkcs8PrivateKey(file, pair));
    }

    private int listRemote(Path directory, String sshCommand, String path) throws Exception {
        String url = "ssh://git@127.0.0.1:" + gitSshServerService.getBoundPort() + "/" + path;
        return GitSshRoundtripIntegrationTest.runGit(directory, sshCommand, "ls-remote", url).exitCode();
    }

    @Test
    void pagesAndNotificationsAreTranslated() throws IOException {
        assertEquals(Set.of(), SourceTexts.missing("dev_i18n", Locale.ENGLISH, Locale.GERMAN));
    }
}
