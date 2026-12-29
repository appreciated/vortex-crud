package com.github.appreciated.vortex_crud.demo.devplatform;

import org.jooq.DSLContext;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import com.github.appreciated.vortex_crud.core.security.CurrentUser;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.ReviewVerdict;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PullRequestReviewRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.service.PullRequests;
import com.github.appreciated.vortex_crud.core.config.model.Collection;
import com.github.appreciated.vortex_crud.core.config.model.CustomViewFactoryRoute;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.RouteRendererSingleChild;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.PullRequestState;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.CommentRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.IssueRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PullRequestRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.RepositoryRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.PULL_REQUEST;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.COMMENT;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.ISSUE;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.MILESTONE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/** Saves what the forms ask for. The application adds the rest. */
@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
@SuppressWarnings("unchecked")
class CollaborationTest {
    private static final int ERIKA = 2;

    @Autowired VortexCrudConfigService<?, ?, ?> config;
    @Autowired DSLContext dsl;
    @Autowired CurrentUser currentUser;
    @MockitoSpyBean GitService gitService;

    @BeforeEach
    void signInWithOwnRepository(@TempDir Path directory) {
        doReturn(directory.resolve("demo-repo")).when(gitService).getRepositoryDir(1);
        gitService.initRepository(1);
        signIn("erika@musterfrau.de");
    }

    private static void signIn(String username) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(username, null, List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void pullRequestsGetANumberAndAnAuthorAndNeedExistingBranches() {
        var pullRequest = new PullRequestRecord();
        pullRequest.setRepositoryId(1);
        pullRequest.setTitle("Add a changelog");
        pullRequest.setSourceBranch("feature-branch");
        pullRequest.setTargetBranch("man");
        var store = store("my-pull-requests");
        assertThrows(HookValidationException.class, () -> store.insertRecord(pullRequest));
        pullRequest.setTargetBranch("main");
        store.insertRecord(pullRequest);
        assertTrue(pullRequest.getPrNumber() > 1);
        assertEquals(ERIKA, pullRequest.getAuthorId());
        assertEquals(PullRequestState.OPEN, pullRequest.getState());
    }

    @Test
    void requestedChangesBlockTheMergeUntilTheReviewerApproves() {
        var pullRequests = new PullRequests(dsl, gitService, currentUser);
        PullRequestRecord greeting = greeting();
        assertThrows(HookValidationException.class, () -> merge(greeting()), "Erika has no write access");
        assertThrows(HookValidationException.class, () -> review(pullRequests, ReviewVerdict.APPROVED, null), "Erika is the author");

        signIn("max@mustermann.de");
        assertThrows(HookValidationException.class, () -> review(pullRequests, ReviewVerdict.CHANGES_REQUESTED, " "));
        review(pullRequests, ReviewVerdict.CHANGES_REQUESTED, "Please add a test");
        assertThrows(HookValidationException.class, () -> merge(greeting()));
        assertEquals(PullRequestState.OPEN, greeting().getState());
        assertFalse(gitService.getFileContent(1, "src/Main.java").contains("args[0]"));

        review(pullRequests, ReviewVerdict.APPROVED, null);
        merge(greeting());
        PullRequestRecord merged = greeting();
        assertNotNull(merged.getMergedAt());
        assertTrue(gitService.getFileContent(1, "src/Main.java").contains("args[0]"));
        assertEquals(0, pullRequests.compare(greeting).orElseThrow().commits().size());
        assertEquals("src/Main.java", pullRequests.compare(merged).orElseThrow().files().getFirst().path());

        merged.setState(PullRequestState.OPEN);
        assertThrows(HookValidationException.class, () -> store("my-pull-requests").updateRecordById(merged));
    }

    @Test
    void issuesAndPullRequestsWithTheSameIdKeepTheirOwnComments() {
        var comment = new CommentRecord();
        comment.setEntityId(1);
        comment.setContent("Only for the pull request");
        comments("my-pull-requests").insertRecord(comment);
        assertEquals(ERIKA, comment.getAuthorId());

        assertTrue(contents("my-pull-requests").contains("Only for the pull request"));
        assertFalse(contents("my-issues").contains("Only for the pull request"));
        assertFalse(contents("my-issues").isEmpty());
    }

    @Test
    void onlyTheAuthorChangesAndDeletesAComment() {
        var comment = new CommentRecord();
        comment.setEntityId(1);
        comment.setContent("Looks good");
        var comments = comments("my-issues");
        comments.insertRecord(comment);

        signIn("max@mustermann.de");
        comment.setContent("Looks bad");
        assertThrows(HookValidationException.class, () -> comments.updateRecordById(comment));
        assertThrows(HookValidationException.class, () -> comments.deleteRecord(comment));
        signIn("erika@musterfrau.de");
        comments.updateRecordById(comment);
        comments.deleteRecord(comment);
        assertFalse(contents("my-issues").contains("Looks bad"));
    }

    @Test
    void issuesOnlyGetMilestonesOfTheirRepository() {
        int otherMilestone = dsl.fetchValue(MILESTONE.ID, MILESTONE.REPOSITORY_ID.eq(2).and(MILESTONE.TITLE.eq("v1.0")));
        var issue = new IssueRecord();
        issue.setRepositoryId(1);
        issue.setTitle("Plan the release");
        issue.setMilestoneId(otherMilestone);
        assertThrows(HookValidationException.class, () -> store("my-issues").insertRecord(issue));
        issue.setMilestoneId(dsl.fetchValue(MILESTONE.ID, MILESTONE.REPOSITORY_ID.eq(1).and(MILESTONE.TITLE.eq("v1.0"))));
        store("my-issues").insertRecord(issue);
        issue.setMilestoneId(otherMilestone);
        assertThrows(HookValidationException.class, () -> store("my-issues").updateRecordById(issue));

        assertFalse(dsl.fetchExists(dsl.selectOne().from(ISSUE).join(MILESTONE).on(MILESTONE.ID.eq(ISSUE.MILESTONE_ID)).where(MILESTONE.REPOSITORY_ID.ne(ISSUE.REPOSITORY_ID))));
        assertFalse(dsl.fetchExists(dsl.selectOne().from(PULL_REQUEST).join(MILESTONE).on(MILESTONE.ID.eq(PULL_REQUEST.MILESTONE_ID)).where(MILESTONE.REPOSITORY_ID.ne(PULL_REQUEST.REPOSITORY_ID))));
    }

    @Test
    void newRepositoriesCanBeCloned() {
        doReturn(null).when(gitService).initBareRepository(anyInt(), any());
        var repository = new RepositoryRecord();
        repository.setName("Handbook");
        repository.setSlug("handbook");
        store("repositories").insertRecord(repository);
        assertEquals(ERIKA, repository.getOwnerId());
        verify(gitService).initBareRepository(repository.getId(), "main");
    }

    private PullRequestRecord greeting() {
        return dsl.fetchSingle(PULL_REQUEST, PULL_REQUEST.SOURCE_BRANCH.eq("greeting"));
    }

    private void merge(PullRequestRecord pullRequest) {
        pullRequest.setState(PullRequestState.MERGED);
        store("my-pull-requests").updateRecordById(pullRequest);
    }

    private void review(PullRequests pullRequests, ReviewVerdict verdict, String content) {
        var review = new PullRequestReviewRecord();
        review.setPullRequestId(greeting().getId());
        review.setVerdict(verdict);
        review.setContent(content);
        pullRequests.reviews().insertRecord(review);
    }

    private List<String> contents(String route) {
        return comments(route).getRecordsFromTableWhereColumnEquals(COMMENT.ENTITY_ID, 1, 0, 100).stream()
                .map(record -> ((CommentRecord) record).getContent()).toList();
    }

    private VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> store(String route) {
        return (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) config.configuration().routes().get(route).dataStoreInstance();
    }

    private VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> comments(String route) {
        var page = ((RouteRendererSingleChild<?, ?, ?>) config.configuration().routes().get(route)).form();
        var form = (FormRoute<?, ?, ?>) (page instanceof CustomViewFactoryRoute<?, ?, ?> custom ? custom.form() : page);
        return (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) form.fields().stream()
                .filter(Collection.class::isInstance).map(field -> (Collection<?, ?, ?>) field)
                .filter(collection -> collection.oneToMany() != null && COMMENT.ENTITY_ID.equals(collection.oneToMany().getReferenceField(null)))
                .findFirst().orElseThrow().dataStoreInstance();
    }
}
