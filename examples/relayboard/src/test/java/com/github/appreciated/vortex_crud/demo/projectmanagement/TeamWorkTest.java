package com.github.appreciated.vortex_crud.demo.projectmanagement;

import com.github.appreciated.vortex_crud.core.config.model.Collection;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.KanbanRoute;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.*;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import org.jooq.DSLContext;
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

import java.util.List;

import static com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

/** Saves what the forms ask for. The application adds the rest. */
@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
@SuppressWarnings("unchecked")
class TeamWorkTest {
    private static final int ERIKA = 2;

    @Autowired VortexCrudConfigService<?, ?, ?> config;
    @Autowired DSLContext dsl;

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("erika@musterfrau.de", null, List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void newProjectsBelongToTheirCreatorAndTasksAreNumberedPerProject() {
        var project = new ProjectRecord();
        project.setName("Website");
        project.setCode("WEB");
        store("projects").insertRecord(project);
        assertEquals(ERIKA, project.getOwnerId());
        assertEquals("owner", dsl.select(PROJECT_MEMBER.ROLE).from(PROJECT_MEMBER)
                .where(PROJECT_MEMBER.PROJECT_ID.eq(project.getId()), PROJECT_MEMBER.USER_ID.eq(ERIKA)).fetchOne(PROJECT_MEMBER.ROLE));

        var task = task("Write the copy", project.getId(), null);
        assertEquals(1, task.getTaskNumber());
        assertEquals(ERIKA, task.getReporterId());
        assertEquals(2, task("Choose photos", project.getId(), null).getTaskNumber());
        var subtask = task("Ask for permission", null, task.getId());
        assertEquals(project.getId(), subtask.getProjectId());
        assertEquals(3, subtask.getTaskNumber());
        assertThrows(HookValidationException.class, () -> task("Without a project", null, null));
    }

    @Test
    void commentsAndTimesAreSavedForTheSignedInUser() {
        var comment = new TaskCommentRecord();
        comment.setTaskId(1);
        comment.setContent("Looks good");
        collection(TASK_COMMENT.TASK_ID).insertRecord(comment);
        assertEquals(ERIKA, comment.getAuthorId());
        assertNotNull(comment.getCreatedAt());

        var time = new TimeEntryRecord();
        time.setTaskId(1);
        time.setHoursSpent(1.5f);
        time.setEntryDate(java.time.LocalDate.now());
        collection(TIME_ENTRY.TASK_ID).insertRecord(time);
        assertEquals(ERIKA, time.getUserId());
    }

    private TaskRecord task(String title, Integer project, Integer parent) {
        var task = new TaskRecord();
        task.setTitle(title);
        task.setProjectId(project);
        task.setParentTaskId(parent);
        store("my-tasks").insertRecord(task);
        return task;
    }

    private VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> store(String route) {
        return (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) config.configuration().routes().get(route).dataStoreInstance();
    }

    private VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> collection(TableField<?, ?> reference) {
        var form = (FormRoute<?, ?, ?>) ((KanbanRoute<?, ?, ?>) config.configuration().routes().get("my-tasks")).form();
        return (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) form.fields().stream()
                .filter(Collection.class::isInstance).map(field -> (Collection<?, ?, ?>) field)
                .filter(collection -> collection.oneToMany() != null && reference.equals(collection.oneToMany().getReferenceField(null)))
                .findFirst().orElseThrow().dataStoreInstance();
    }
}
