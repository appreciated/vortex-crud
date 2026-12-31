package com.github.appreciated.vortex_forge.demo.devplatform.service;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.ObjectLoader;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.merge.MergeStrategy;
import org.eclipse.jgit.merge.Merger;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevTree;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.revwalk.filter.RevFilter;
import org.eclipse.jgit.treewalk.AbstractTreeIterator;
import org.eclipse.jgit.treewalk.CanonicalTreeParser;
import org.eclipse.jgit.treewalk.EmptyTreeIterator;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.PathFilter;
import org.eclipse.jgit.util.io.NullOutputStream;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class GitService {

    private final Path repoRoot;

    public GitService() {
        this(Path.of("repositories"));
    }

    public GitService(Path repoRoot) {
        this.repoRoot = repoRoot;
    }

    public Path getRepoRoot() {
        return repoRoot;
    }

    /** Named by the id, because the slug can change. */
    public Path getRepositoryDir(int repositoryId) {
        return repoRoot.resolve(String.valueOf(repositoryId));
    }

    public void initRepository(int repositoryId) {
        File repoDir = getRepositoryDir(repositoryId).toFile();
        if (!repoDir.exists()) {
            try {
                Git.init().setDirectory(repoDir).setInitialBranch("main").call();
                createDummyFiles(repoDir);
            } catch (Exception e) {
                throw new RuntimeException("Failed to init repository", e);
            }
        }
    }

    public Path initBareRepository(int repositoryId) {
        return initBareRepository(repositoryId, "master");
    }

    public Path initBareRepository(int repositoryId, String defaultBranch) {
        File repoDir = getRepositoryDir(repositoryId).toFile();
        if (!repoDir.exists()) {
            try (Git ignored = Git.init().setDirectory(repoDir).setBare(true).setInitialBranch(defaultBranch).call()) {
                // initialized bare repository for remote clone/push
            } catch (Exception e) {
                throw new RuntimeException("Failed to init bare repository", e);
            }
        }
        return repoDir.toPath();
    }

    public List<CommitEntry> listCommits(int repositoryId) {
        File repoDir = getRepositoryDir(repositoryId).toFile();
        List<CommitEntry> commits = new ArrayList<>();
        if (!repoDir.exists()) {
            return commits;
        }
        try (Git git = Git.open(repoDir)) {
            ObjectId head = git.getRepository().resolve("HEAD");
            if (head == null) {
                return commits;
            }
            for (RevCommit commit : git.log().add(head).call()) {
                commits.add(new CommitEntry(
                        commit.getName(),
                        commit.getShortMessage(),
                        commit.getAuthorIdent() != null ? commit.getAuthorIdent().getName() : ""
                ));
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to list commits for " + repositoryId, e);
        }
        return commits;
    }

    public List<String> listBranches(int repositoryId) {
        File repoDir = getRepositoryDir(repositoryId).toFile();
        List<String> branches = new ArrayList<>();
        if (!repoDir.exists()) {
            return branches;
        }
        try (Git git = Git.open(repoDir)) {
            for (Ref ref : git.branchList().call()) {
                branches.add(Repository.shortenRefName(ref.getName()));
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to list branches for " + repositoryId, e);
        }
        return branches;
    }

    private void createDummyFiles(File repoDir) throws Exception {
         try (Git git = Git.open(repoDir)) {
            File readme = new File(repoDir, "README.md");
            Files.writeString(readme.toPath(), "# Demo Repository\n\nThis is a sample repository.");
            git.add().addFilepattern("README.md").call();

            File srcDir = new File(repoDir, "src");
            srcDir.mkdirs();
            File main = new File(srcDir, "Main.java");
            Files.writeString(main.toPath(), "public class Main {\n    public static void main(String[] args) {\n        System.out.println(\"Hello World!\");\n    }\n}");
            git.add().addFilepattern("src/Main.java").call();

            git.commit().setMessage("Initial commit").call();

            git.checkout().setCreateBranch(true).setName("feature-branch").call();
            Files.writeString(repoDir.toPath().resolve(".gitignore"), "build/\n*.class\n");
            git.add().addFilepattern(".gitignore").call();
            git.commit().setMessage("Ignore build results").call();

            git.checkout().setName("main").call();
            git.checkout().setCreateBranch(true).setName("greeting").call();
            Files.writeString(main.toPath(), "public class Main {\n    public static void main(String[] args) {\n        String name = args.length > 0 ? args[0] : \"World\";\n        System.out.println(\"Hello \" + name + \"!\");\n    }\n}");
            git.add().addFilepattern("src/Main.java").call();
            git.commit().setMessage("Greet people by name").call();
            git.checkout().setName("main").call();
         }
    }

    public List<FileEntry> listFiles(int repositoryId, String path) {
        File repoDir = getRepositoryDir(repositoryId).toFile();
        List<FileEntry> files = new ArrayList<>();

        if (!repoDir.exists()) {
             return files;
        }

        try (Git git = Git.open(repoDir)) {
            Repository repository = git.getRepository();
            ObjectId lastCommitId = repository.resolve("HEAD");
            if (lastCommitId == null) return files;

            try (RevWalk revWalk = new RevWalk(repository)) {
                RevCommit commit = revWalk.parseCommit(lastCommitId);
                RevTree tree = commit.getTree();

                if (path == null || path.isEmpty() || path.equals("/")) {
                    try (TreeWalk treeWalk = new TreeWalk(repository)) {
                        treeWalk.addTree(tree);
                        treeWalk.setRecursive(false);
                        while (treeWalk.next()) {
                            files.add(new FileEntry(
                                treeWalk.getNameString(),
                                treeWalk.getPathString(),
                                treeWalk.isSubtree()
                            ));
                        }
                    }
                } else {
                    try (TreeWalk treeWalk = TreeWalk.forPath(repository, path, tree)) {
                        if (treeWalk != null && treeWalk.isSubtree()) {
                             treeWalk.enterSubtree();
                             while (treeWalk.next()) {
                                 files.add(new FileEntry(
                                     treeWalk.getNameString(),
                                     treeWalk.getPathString(),
                                     treeWalk.isSubtree()
                                 ));
                             }
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return files;
    }

    public String getFileContent(int repositoryId, String path) {
         File repoDir = getRepositoryDir(repositoryId).toFile();
         if (!repoDir.exists()) return null;

         try (Git git = Git.open(repoDir)) {
            Repository repository = git.getRepository();
            ObjectId lastCommitId = repository.resolve("HEAD");
            if (lastCommitId == null) return null;

            try (RevWalk revWalk = new RevWalk(repository)) {
                RevCommit commit = revWalk.parseCommit(lastCommitId);
                RevTree tree = commit.getTree();

                try (TreeWalk treeWalk = TreeWalk.forPath(repository, path, tree)) {
                    if (treeWalk == null) return null;

                    ObjectId objectId = treeWalk.getObjectId(0);
                    ObjectLoader loader = repository.open(objectId);

                    return new String(loader.getBytes(), StandardCharsets.UTF_8);
                }
            }
         } catch (Exception e) {
             e.printStackTrace();
             return null;
         }
    }

    /** What the source branch adds since it left the target branch, or empty if one of them doesn't exist. */
    public Optional<Comparison> compareBranches(int repositoryId, String source, String target) {
        return inRepository(repositoryId, repository -> compare(repository, branch(repository, target), branch(repository, source)));
    }

    /** What a merge brought in. Works after its source branch has moved on or was deleted. */
    public Optional<Comparison> compareMerged(int repositoryId, String mergeCommit) {
        return inRepository(repositoryId, repository -> compare(repository, repository.resolve(mergeCommit + "^1"), repository.resolve(mergeCommit + "^2")));
    }

    /** The changes of one file as a unified diff. */
    public String diff(int repositoryId, Comparison comparison, String path) {
        return inRepository(repositoryId, repository -> {
            var out = new ByteArrayOutputStream();
            try (var formatter = new DiffFormatter(out); var walk = new RevWalk(repository)) {
                formatter.setRepository(repository);
                formatter.setPathFilter(PathFilter.create(path));
                formatter.format(tree(walk, comparison.base()), tree(walk, comparison.head()));
            }
            return Optional.of(out.toString(StandardCharsets.UTF_8));
        }).orElse("");
    }

    /** Adds a merge commit to the target branch and returns its hash. */
    public String merge(int repositoryId, String source, String target, String message, String author) {
        return inRepository(repositoryId, repository -> {
            ObjectId ours = branch(repository, target);
            ObjectId theirs = branch(repository, source);
            Merger merger = MergeStrategy.RECURSIVE.newMerger(repository, true);
            if (!merger.merge(ours, theirs)) {
                throw new IllegalStateException(source + " has conflicts with " + target);
            }
            try (ObjectInserter inserter = repository.newObjectInserter()) {
                var commit = new CommitBuilder();
                commit.setTreeId(merger.getResultTreeId());
                commit.setParentIds(ours, theirs);
                commit.setAuthor(new PersonIdent(author, author));
                commit.setCommitter(commit.getAuthor());
                commit.setMessage(message);
                ObjectId hash = inserter.insert(commit);
                inserter.flush();

                RefUpdate update = repository.updateRef(Constants.R_HEADS + target);
                update.setNewObjectId(hash);
                update.setExpectedOldObjectId(ours);
                RefUpdate.Result result = update.update();
                if (result != RefUpdate.Result.FAST_FORWARD) {
                    throw new IllegalStateException("Branch " + target + " wasn't updated: " + result);
                }
                return Optional.of(hash.name());
            }
        }).orElseThrow();
    }

    private Optional<Comparison> compare(Repository repository, ObjectId target, ObjectId source) throws IOException {
        if (target == null || source == null) {
            return Optional.empty();
        }
        try (var walk = new RevWalk(repository); var formatter = new DiffFormatter(NullOutputStream.INSTANCE)) {
            walk.setRevFilter(RevFilter.MERGE_BASE);
            walk.markStart(List.of(walk.parseCommit(target), walk.parseCommit(source)));
            RevCommit base = walk.next();

            walk.reset();
            walk.setRevFilter(RevFilter.ALL);
            walk.markStart(walk.parseCommit(source));
            walk.markUninteresting(walk.parseCommit(target));
            List<CommitEntry> commits = new ArrayList<>();
            for (RevCommit commit : walk) {
                commits.add(new CommitEntry(commit.getName(), commit.getShortMessage(), commit.getAuthorIdent().getName()));
            }

            String baseHash = base == null ? null : base.getName();
            formatter.setRepository(repository);
            List<ChangedFile> files = formatter.scan(tree(walk, baseHash), tree(walk, source.name())).stream()
                    .map(entry -> new ChangedFile(entry.getPath(DiffEntry.Side.NEW).equals(DiffEntry.DEV_NULL)
                            ? entry.getOldPath() : entry.getNewPath(), entry.getChangeType()))
                    .toList();
            boolean mergeable = MergeStrategy.RECURSIVE.newMerger(repository, true).merge(false, target, source);
            return Optional.of(new Comparison(baseHash, source.name(), commits, files, mergeable));
        }
    }

    private ObjectId branch(Repository repository, String name) throws IOException {
        Ref branch = repository.exactRef(Constants.R_HEADS + name);
        return branch == null ? null : branch.getObjectId();
    }

    /** The files of a commit, or none for branches without a common commit. */
    private AbstractTreeIterator tree(RevWalk walk, String commit) throws IOException {
        return commit == null ? new EmptyTreeIterator()
                : new CanonicalTreeParser(null, walk.getObjectReader(), walk.parseCommit(ObjectId.fromString(commit)).getTree());
    }

    private <T> Optional<T> inRepository(int repositoryId, GitCall<T> call) {
        File directory = getRepositoryDir(repositoryId).toFile();
        if (!directory.exists()) {
            return Optional.empty();
        }
        try (Git git = Git.open(directory)) {
            return call.apply(git.getRepository());
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read repository " + repositoryId, e);
        }
    }

    private interface GitCall<T> {
        Optional<T> apply(Repository repository) throws IOException;
    }

    /** @param base the last common commit, or null if there is none */
    public record Comparison(String base, String head, List<CommitEntry> commits, List<ChangedFile> files, boolean mergeable) {}

    public record ChangedFile(String path, DiffEntry.ChangeType change) {}

    public record FileEntry(String name, String path, boolean isDirectory) {}

    public record CommitEntry(String hash, String message, String author) {}
}
