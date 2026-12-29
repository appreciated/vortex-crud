package com.github.appreciated.vortex_crud.demo.devplatform;

import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService;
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
        git.initRepository("demo");
    }

    @Test
    void comparesABranchWithTheCommitWhereItStarted() throws Exception {
        commitOnMain("NOTES.md", "Added later");
        var comparison = git.compareBranches("demo", "greeting", "main").orElseThrow();
        assertEquals(List.of("Greet people by name"), comparison.commits().stream().map(GitService.CommitEntry::message).toList());
        assertEquals(List.of(new GitService.ChangedFile("src/Main.java", ChangeType.MODIFY)), comparison.files());
        assertTrue(comparison.mergeable());
        String diff = git.diff("demo", comparison, "src/Main.java");
        assertTrue(diff.contains("-        System.out.println(\"Hello World!\");"), diff);
        assertTrue(git.compareBranches("demo", "missing", "main").isEmpty());
    }

    @Test
    void mergesKeepBothSidesAndConflictsChangeNothing() throws Exception {
        commitOnMain("NOTES.md", "Added later");
        git.merge("demo", "feature-branch", "main", "Merge", "max@mustermann.de");
        assertNotNull(git.getFileContent("demo", "NOTES.md"));
        assertNotNull(git.getFileContent("demo", ".gitignore"));

        commitOnMain("src/Main.java", "Something else");
        assertFalse(git.compareBranches("demo", "greeting", "main").orElseThrow().mergeable());
        assertThrows(IllegalStateException.class, () -> git.merge("demo", "greeting", "main", "Merge", "max@mustermann.de"));
        assertEquals("Something else", git.getFileContent("demo", "src/Main.java"));
    }

    private void commitOnMain(String file, String content) throws Exception {
        try (Git repository = Git.open(directory.resolve("demo").toFile())) {
            repository.reset().setMode(org.eclipse.jgit.api.ResetCommand.ResetType.HARD).call();
            Files.writeString(directory.resolve("demo").resolve(file), content);
            repository.add().addFilepattern(file).call();
            repository.commit().setMessage("Change " + file).call();
        }
    }
}
