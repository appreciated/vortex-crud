package com.github.appreciated.vortex_forge.demo.devplatform;

import com.github.appreciated.vortex_forge.demo.devplatform.service.GitService;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.diff.DiffEntry.ChangeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GitServiceTest {
    @TempDir Path directory;
    private GitService git;

    @BeforeEach
    void createRepository() {
        git = new GitService(directory);
        git.initRepository(1);
    }

    @Test
    void comparesABranchWithTheCommitWhereItStarted() throws Exception {
        commitOnMain("NOTES.md", "Added later");
        var comparison = git.compareBranches(1, "greeting", "main").orElseThrow();
        assertEquals(List.of("Greet people by name"), comparison.commits().stream().map(GitService.CommitEntry::message).toList());
        assertEquals(List.of(new GitService.ChangedFile("src/Main.java", ChangeType.MODIFY)), comparison.files());
        assertTrue(comparison.mergeable());
        String diff = git.diff(1, comparison, "src/Main.java");
        assertTrue(diff.contains("-        System.out.println(\"Hello World!\");"), diff);
        assertTrue(git.compareBranches(1, "missing", "main").isEmpty());
    }

    @Test
    void mergesKeepBothSidesAndConflictsChangeNothing() throws Exception {
        commitOnMain("NOTES.md", "Added later");
        git.merge(1, "feature-branch", "main", "Merge", "max@mustermann.de");
        assertNotNull(git.getFileContent(1, "NOTES.md"));
        assertNotNull(git.getFileContent(1, ".gitignore"));

        commitOnMain("src/Main.java", "Something else");
        assertFalse(git.compareBranches(1, "greeting", "main").orElseThrow().mergeable());
        assertThrows(IllegalStateException.class, () -> git.merge(1, "greeting", "main", "Merge", "max@mustermann.de"));
        assertEquals("Something else", git.getFileContent(1, "src/Main.java"));
    }

    private void commitOnMain(String file, String content) throws Exception {
        try (Git repository = Git.open(directory.resolve("1").toFile())) {
            repository.reset().setMode(org.eclipse.jgit.api.ResetCommand.ResetType.HARD).call();
            Files.writeString(directory.resolve("1").resolve(file), content);
            repository.add().addFilepattern(file).call();
            repository.commit().setMessage("Change " + file).call();
        }
    }
}
