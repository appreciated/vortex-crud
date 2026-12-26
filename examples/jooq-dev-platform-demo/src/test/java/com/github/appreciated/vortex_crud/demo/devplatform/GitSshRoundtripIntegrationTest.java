package com.github.appreciated.vortex_crud.demo.devplatform;

import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService;
import org.apache.sshd.git.GitLocationResolver;
import org.apache.sshd.git.pack.GitPackCommandFactory;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Full end-to-end Git roundtrip integration test for the Development Platform demo:
 * <ol>
 *     <li>Initializes a bare Git repository managed by {@link GitService}</li>
 *     <li>Starts an embedded SSH Git server with RSA public-key authentication</li>
 *     <li>Generates a 2048-bit RSA key pair (authorized) and a second key pair (unauthorized)</li>
 *     <li>Runs the real {@code git} CLI client over SSH ({@code clone}, {@code commit}, {@code push})</li>
 *     <li>Verifies the pushed commit, branch, and file content via {@link GitService}</li>
 *     <li>Verifies that an unauthorized RSA key is rejected by the SSH Git server</li>
 * </ol>
 */
class GitSshRoundtripIntegrationTest {

    @Test
    void fullGitCloneCommitPushRoundtripWithRsaKeyAuthentication(@TempDir(cleanup = CleanupMode.NEVER) Path tempDir) throws Exception {
        Path reposRoot = tempDir.resolve("server-repos");
        Files.createDirectories(reposRoot);

        GitService gitService = new GitService(reposRoot);
        String repoSlug = "demo-app.git";
        gitService.initBareRepository(repoSlug);

        // Generate authorized and unauthorized 2048-bit RSA key pairs
        KeyPair authorizedKeyPair = generateRsaKeyPair();
        KeyPair unauthorizedKeyPair = generateRsaKeyPair();

        Path authorizedPrivateKeyFile = writePkcs8PrivateKey(tempDir.resolve("authorized_id_rsa"), authorizedKeyPair);
        Path unauthorizedPrivateKeyFile = writePkcs8PrivateKey(tempDir.resolve("unauthorized_id_rsa"), unauthorizedKeyPair);

        // Start embedded SSH Git server on an ephemeral port
        SshServer sshd = SshServer.setUpDefaultServer();
        sshd.setHost("127.0.0.1");
        sshd.setPort(0);
        sshd.setKeyPairProvider(new SimpleGeneratorHostKeyProvider(tempDir.resolve("hostkey.ser")));
        PublicKey expectedPublicKey = authorizedKeyPair.getPublic();
        sshd.setPublickeyAuthenticator((username, key, session) ->
                "git".equals(username) && expectedPublicKey.equals(key)
        );
        sshd.setCommandFactory(new GitPackCommandFactory(GitLocationResolver.constantPath(reposRoot)));
        sshd.start();

        try {
            int port = sshd.getPort();
            String remoteUrl = "ssh://git@127.0.0.1:" + port + "/" + repoSlug;
            String authorizedSshCmd = buildGitSshCommand(authorizedPrivateKeyFile);
            String unauthorizedSshCmd = buildGitSshCommand(unauthorizedPrivateKeyFile);

            // 1. Unauthorized RSA key must be rejected
            Path rejectedCloneDir = tempDir.resolve("rejected-clone");
            ProcessResult unauthorizedResult = runGit(tempDir, unauthorizedSshCmd, "clone", remoteUrl, rejectedCloneDir.toString());
            assertNotEquals(0, unauthorizedResult.exitCode(),
                    "Clone with unauthorized RSA key should fail, output: " + unauthorizedResult.output());

            // 2. Clone with authorized RSA key
            Path workDir = tempDir.resolve("client-clone");
            assertGitSuccess(runGit(tempDir, authorizedSshCmd, "clone", remoteUrl, workDir.toString()));

            // 3. Configure git author, create file, commit, and push over SSH
            assertGitSuccess(runGit(workDir, authorizedSshCmd, "config", "user.name", "Demo Developer"));
            assertGitSuccess(runGit(workDir, authorizedSshCmd, "config", "user.email", "dev@example.com"));
            assertGitSuccess(runGit(workDir, authorizedSshCmd, "checkout", "-B", "main"));

            Path pushedFile = workDir.resolve("hello.txt");
            String expectedContent = "Hello from Vortex CRUD Git SSH E2E test!\n";
            Files.writeString(pushedFile, expectedContent, StandardCharsets.UTF_8);

            assertGitSuccess(runGit(workDir, authorizedSshCmd, "add", "hello.txt"));
            assertGitSuccess(runGit(workDir, authorizedSshCmd, "commit", "-m", "Add hello.txt via RSA SSH push"));
            assertGitSuccess(runGit(workDir, authorizedSshCmd, "push", "-u", "origin", "main"));

            // Point bare repo HEAD to refs/heads/main so GitService.listFiles/getFileContent resolve HEAD
            Files.writeString(reposRoot.resolve(repoSlug).resolve("HEAD"), "ref: refs/heads/main\n", StandardCharsets.UTF_8);

            // 4. Verify pushed commit, branch, and file content via GitService
            List<String> branches = gitService.listBranches(repoSlug);
            assertTrue(branches.contains("main"), "Expected 'main' branch in server repo, got: " + branches);

            List<GitService.CommitEntry> commits = gitService.listCommits(repoSlug);
            assertEquals(1, commits.size(), "Expected 1 commit on server");
            assertEquals("Add hello.txt via RSA SSH push", commits.getFirst().message());
            assertEquals("Demo Developer", commits.getFirst().author());

            List<GitService.FileEntry> files = gitService.listFiles(repoSlug, "");
            assertTrue(files.stream().anyMatch(f -> "hello.txt".equals(f.name()) && !f.isDirectory()),
                    "Expected hello.txt in server repository root, got: " + files);
            assertEquals(expectedContent, gitService.getFileContent(repoSlug, "hello.txt"));

            // 5. Second client clones from the server and receives the pushed file
            Path secondClientDir = tempDir.resolve("second-client");
            assertGitSuccess(runGit(tempDir, authorizedSshCmd, "clone", remoteUrl, secondClientDir.toString()));
            assertEquals(expectedContent, Files.readString(secondClientDir.resolve("hello.txt"), StandardCharsets.UTF_8).replace("\r\n", "\n"));
        } finally {
            sshd.stop(true);
        }
    }

    private static KeyPair generateRsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static Path writePkcs8PrivateKey(Path path, KeyPair keyPair) throws IOException {
        String encoded = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(keyPair.getPrivate().getEncoded());
        String pem = "-----BEGIN PRIVATE KEY-----\n" + encoded + "\n-----END PRIVATE KEY-----\n";
        Files.writeString(path, pem, StandardCharsets.US_ASCII);
        // Restrict permissions on POSIX systems (ignored on Windows)
        path.toFile().setReadable(false, false);
        path.toFile().setReadable(true, true);
        path.toFile().setWritable(false, false);
        path.toFile().setWritable(true, true);
        return path;
    }

    private static String buildGitSshCommand(Path privateKeyFile) {
        String normalizedKeyPath = privateKeyFile.toAbsolutePath().toString().replace("\\", "/");
        return "ssh -i \"" + normalizedKeyPath + "\" -o StrictHostKeyChecking=no -o UserKnownHostsFile=/dev/null -o IdentitiesOnly=yes -o BatchMode=yes";
    }

    private static ProcessResult runGit(Path workingDir, String gitSshCommand, String... args) throws Exception {
        List<String> command = new java.util.ArrayList<>();
        command.add("git");
        command.addAll(List.of(args));

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(workingDir.toFile());
        pb.redirectErrorStream(true);
        Map<String, String> env = pb.environment();
        env.put("GIT_SSH_COMMAND", gitSshCommand);
        env.put("GIT_TERMINAL_PROMPT", "0");

        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        return new ProcessResult(exitCode, output);
    }

    private static void assertGitSuccess(ProcessResult result) {
        assertEquals(0, result.exitCode(), "Git command failed (exit " + result.exitCode() + "):\n" + result.output());
    }

    private record ProcessResult(int exitCode, String output) {}
}
