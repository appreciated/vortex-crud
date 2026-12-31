package com.github.appreciated.vortex_forge.demo.devplatform.service;

import com.github.appreciated.vortex_forge.demo.devplatform.security.RepositoryAccess;
import org.jooq.impl.DSL;
import org.apache.sshd.common.AttributeRepository;
import java.util.Optional;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.UserSshKeyRecord;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.sshd.common.config.keys.AuthorizedKeyEntry;
import org.apache.sshd.common.config.keys.KeyUtils;
import org.apache.sshd.common.config.keys.PublicKeyEntry;
import org.apache.sshd.git.GitLocationResolver;
import org.apache.sshd.git.pack.GitPackCommandFactory;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.jooq.DSLContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.security.PublicKey;
import java.util.List;

import static com.github.appreciated.vortex_forge.demo.devplatform.jooq.Tables.REPOSITORY;
import static com.github.appreciated.vortex_forge.demo.devplatform.jooq.Tables.USERS;
import static com.github.appreciated.vortex_forge.demo.devplatform.jooq.Tables.USER_SSH_KEY;

/**
 * Embedded SSH Git server for the Dev Platform demo.
 * <p>
 * Authenticates incoming SSH public keys against {@code USER_SSH_KEY} records and serves bare Git repositories from {@link GitService#getRepoRoot()}.
 * Disabled by default ({@code devplatform.ssh.enabled=false}) so tests and local runs don't
 * bind ports unexpectedly; set {@code devplatform.ssh.enabled=true} to accept {@code git clone/push}
 * over SSH.
 */
@Component
public class GitSshServerService {

    private static final Logger log = LoggerFactory.getLogger(GitSshServerService.class);

    private static final AttributeRepository.AttributeKey<Integer> USER_ID = new AttributeRepository.AttributeKey<>();

    private final DSLContext dsl;
    private final GitService gitService;
    private final boolean enabled;
    private final int configuredPort;

    private SshServer sshd;

    public GitSshServerService(
            DSLContext dsl,
            GitService gitService,
            @Value("${devplatform.ssh.enabled:false}") boolean enabled,
            @Value("${devplatform.ssh.port:2222}") int configuredPort) {
        this.dsl = dsl;
        this.gitService = gitService;
        this.enabled = enabled;
        this.configuredPort = configuredPort;
    }

    @PostConstruct
    public void autoStartIfEnabled() throws IOException {
        if (enabled) {
            start(configuredPort, gitService.getRepoRoot(), gitService.getRepoRoot().resolve(".ssh-hostkey.ser"));
        }
    }

    public synchronized void start(int port, Path reposRoot, Path hostKeyPath) throws IOException {
        if (sshd != null && sshd.isStarted()) {
            return;
        }
        sshd = SshServer.setUpDefaultServer();
        sshd.setHost("127.0.0.1");
        sshd.setPort(port);
        sshd.setKeyPairProvider(new SimpleGeneratorHostKeyProvider(hostKeyPath));
        sshd.setPublickeyAuthenticator((username, incomingKey, session) -> {
            Optional<Integer> owner = findKeyOwner(incomingKey);
            owner.ifPresent(userId -> session.setAttribute(USER_ID, userId));
            return owner.isPresent();
        });
        sshd.setCommandFactory(new GitPackCommandFactory((command, args, session, fileSystem) -> {
            boolean read = "git-upload-pack".equals(args[0]);
            // The library appends this argument to the returned directory
            args[args.length - 1] = String.valueOf(requireRepository(args[args.length - 1], session.getAttribute(USER_ID), read));
            return reposRoot;
        }));
        sshd.start();
        log.info("Dev Platform Git SSH server listening on 127.0.0.1:{}", sshd.getPort());
    }

    private int requireRepository(String path, Integer userId, boolean read) throws IOException {
        String slug = path.replaceAll("^/+|(\\.git)?/*$", "");
        Integer id = dsl.fetchValue(REPOSITORY.ID, REPOSITORY.SLUG.eq(slug).and(RepositoryAccess.visibleTo(DSL.val(userId))));
        if (id == null) {
            throw new IOException("Repository not found");
        }
        if (!read && !dsl.fetchExists(REPOSITORY, REPOSITORY.ID.eq(id).and(RepositoryAccess.writableBy(DSL.val(userId))))) {
            throw new IOException("No permission to push to this repository");
        }
        return id;
    }

    public Optional<Integer> findKeyOwner(PublicKey incomingKey) {
        if (incomingKey == null) {
            return Optional.empty();
        }
        String encoded = PublicKeyEntry.toString(incomingKey).split(" ")[1];
        List<UserSshKeyRecord> storedKeys = dsl.selectFrom(USER_SSH_KEY)
                .where(USER_SSH_KEY.USER_ID.in(DSL.select(USERS.ID).from(USERS).where(RepositoryAccess.mayUseKeys())))
                .and(USER_SSH_KEY.PUBLIC_KEY.contains(encoded)).fetch();
        for (UserSshKeyRecord record : storedKeys) {
            String raw = record.getPublicKey();
            if (raw == null || raw.isBlank()) {
                continue;
            }
            try {
                AuthorizedKeyEntry entry = AuthorizedKeyEntry.parseAuthorizedKeyEntry(raw.trim());
                PublicKey authorized = entry.resolvePublicKey(null, null);
                if (authorized != null && KeyUtils.compareKeys(authorized, incomingKey)) {
                    return Optional.of(record.getUserId());
                }
            } catch (Exception e) {
                log.debug("Ignoring unparseable SSH key id={}: {}", record.getId(), e.getMessage());
            }
        }
        return Optional.empty();
    }

    public int getBoundPort() {
        return sshd != null ? sshd.getPort() : -1;
    }

    @PreDestroy
    public synchronized void stop() {
        if (sshd != null) {
            try {
                sshd.stop(true);
            } catch (IOException e) {
                log.warn("Error stopping Git SSH server", e);
            }
            sshd = null;
        }
    }
}
