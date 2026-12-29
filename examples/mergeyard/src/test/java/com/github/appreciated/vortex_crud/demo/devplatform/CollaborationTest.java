package com.github.appreciated.vortex_crud.demo.devplatform;

import com.github.appreciated.vortex_crud.core.config.model.Collection;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.RouteRendererSingleChild;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.PullRequestState;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.CommentRecord;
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

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.COMMENT;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Saves what the forms ask for. The application adds the rest. */
@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
@SuppressWarnings("unchecked")
class CollaborationTest {
    private static final int ERIKA = 2;

    @Autowired VortexCrudConfigService<?, ?, ?> config;
    @MockitoSpyBean GitService gitService;

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("erika@musterfrau.de", null, List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void pullRequestsGetANumberAndAnAuthorAndStayMerged() {
        var pullRequest = new PullRequestRecord();
        pullRequest.setRepositoryId(1);
        pullRequest.setTitle("Add a changelog");
        pullRequest.setSourceBranch("changelog");
        pullRequest.setTargetBranch("main");
        var store = store("my-pull-requests");
        store.insertRecord(pullRequest);
        assertTrue(pullRequest.getPrNumber() > 1);
        assertEquals(ERIKA, pullRequest.getAuthorId());
        assertEquals(PullRequestState.OPEN, pullRequest.getState());

        pullRequest.setState(PullRequestState.MERGED);
        store.updateRecordById(pullRequest);
        pullRequest.setState(PullRequestState.OPEN);
        assertThrows(HookValidationException.class, () -> store.updateRecordById(pullRequest));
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
    void newRepositoriesCanBeCloned() {
        doReturn(null).when(gitService).initBareRepository(any(), any());
        var repository = new RepositoryRecord();
        repository.setName("Handbook");
        repository.setSlug("handbook");
        store("repositories").insertRecord(repository);
        assertEquals(ERIKA, repository.getOwnerId());
        verify(gitService).initBareRepository("handbook", "main");
    }

    private List<String> contents(String route) {
        return comments(route).getRecordsFromTableWhereColumnEquals(COMMENT.ENTITY_ID, 1, 0, 100).stream()
                .map(record -> ((CommentRecord) record).getContent()).toList();
    }

    private VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> store(String route) {
        return (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) config.configuration().routes().get(route).dataStoreInstance();
    }

    private VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> comments(String route) {
        var form = (FormRoute<?, ?, ?>) ((RouteRendererSingleChild<?, ?, ?>) config.configuration().routes().get(route)).form();
        return (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) form.fields().stream()
                .filter(Collection.class::isInstance).map(field -> (Collection<?, ?, ?>) field)
                .filter(collection -> collection.oneToMany() != null && COMMENT.ENTITY_ID.equals(collection.oneToMany().getReferenceField(null)))
                .findFirst().orElseThrow().dataStoreInstance();
    }
}
