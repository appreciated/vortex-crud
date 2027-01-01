package com.github.appreciated.vortex_forge.demo.projectmanagement;

import com.github.appreciated.vortex_forge.core.config.model.Collection;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.KanbanRoute;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.tables.records.*;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.github.appreciated.vortex_forge.core.config.model.FormRouteProvider;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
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

import static com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

/** Saves what the forms ask for. The application adds the rest. */
@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
@SuppressWarnings("unchecked")
class TeamWorkTest {
    private static final int ERIKA = 2;

    @Autowired VortexConfigService<?, ?, ?> config;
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

    @Test
    void onlyAuthorsChangeAndDeleteTheirComments() {
        var comments = collection(TASK_COMMENT.TASK_ID);
        var foreign = comments.getRecordById(1);
        foreign.set(TASK_COMMENT.CONTENT, "Changed");
        assertThrows(HookValidationException.class, () -> comments.updateRecordById(foreign));
        assertThrows(HookValidationException.class, () -> comments.deleteRecordById(1));
        assertTrue(commentForm().forRecord(foreign).readOnly());

        var own = new TaskCommentRecord();
        own.setTaskId(1);
        own.setContent("Tpyo");
        comments.insertRecord(own);
        assertFalse(commentForm().forRecord(own).readOnly());
        own.setContent("Typo");
        comments.updateRecordById(own);
        comments.deleteRecordById(own.getId());
        assertNull(comments.getRecordById(own.getId()));
    }

    @Test
    void milestonesAndSprintsBelongToTheProjectOfTheTask() {
        assertEquals(0, dsl.fetchCount(TASK.join(MILESTONE).on(MILESTONE.ID.eq(TASK.MILESTONE_ID)), MILESTONE.PROJECT_ID.ne(TASK.PROJECT_ID)));
        assertEquals(0, dsl.fetchCount(TASK.join(SPRINT).on(SPRINT.ID.eq(TASK.SPRINT_ID)), SPRINT.PROJECT_ID.ne(TASK.PROJECT_ID)));

        var task = task("Plan the launch", 2, null);
        task.setMilestoneId(dsl.fetchValue(MILESTONE.ID, MILESTONE.TITLE.eq("Payment Integration")));
        task.setSprintId(dsl.fetchValue(SPRINT.ID, SPRINT.NAME.eq("Sprint 4")));
        store("my-tasks").updateRecordById(task);

        task.setMilestoneId(dsl.fetchValue(MILESTONE.ID, MILESTONE.TITLE.eq("API Gateway")));
        assertThrows(HookValidationException.class, () -> store("my-tasks").updateRecordById(task));
        task.setMilestoneId(null);
        task.setSprintId(dsl.fetchValue(SPRINT.ID, SPRINT.NAME.eq("Sprint 7")));
        assertThrows(HookValidationException.class, () -> store("my-tasks").updateRecordById(task));
    }

    @Test
    void notificationsLinkToTheTaskTheyAreAbout() {
        var task = new TaskRecord();
        task.setTitle("Translate the shop");
        task.setProjectId(3);
        task.setAssigneeId(ERIKA);
        store("my-tasks").insertRecord(task);
        assertEquals("/projects/3/tasks/" + task.getId(), dsl.fetchValue(NOTIFICATION.LINK,
                NOTIFICATION.MESSAGE_PARAMETERS.contains("Translate the shop")));

        var links = dsl.select(DSL.concat(DSL.val("/projects/"), TASK.PROJECT_ID, DSL.val("/tasks/"), TASK.ID)).from(TASK).fetchSet(0, String.class);
        for (var link : dsl.select(NOTIFICATION.LINK).from(NOTIFICATION).where(NOTIFICATION.MESSAGE.like("notification.task-%")).fetch(NOTIFICATION.LINK)) {
            assertTrue(links.contains(link), link);
        }
    }

    private TaskRecord task(String title, Integer project, Integer parent) {
        var task = new TaskRecord();
        task.setTitle(title);
        task.setProjectId(project);
        task.setParentTaskId(parent);
        store("my-tasks").insertRecord(task);
        return task;
    }

    private VortexDataStore<TableField<?, ?>, TableRecord<?>> store(String route) {
        return (VortexDataStore<TableField<?, ?>, TableRecord<?>>) config.configuration().routes().get(route).dataStoreInstance();
    }

    private FormRouteProvider<TableRecord<?>, TableField<?, ?>, ?> commentForm() {
        return (FormRouteProvider<TableRecord<?>, TableField<?, ?>, ?>) taskList(TASK_COMMENT.TASK_ID).form();
    }

    private VortexDataStore<TableField<?, ?>, TableRecord<?>> collection(TableField<?, ?> reference) {
        return (VortexDataStore<TableField<?, ?>, TableRecord<?>>) taskList(reference).dataStoreInstance();
    }

    private Collection<?, ?, ?> taskList(TableField<?, ?> reference) {
        var form = (FormRoute<?, ?, ?>) ((KanbanRoute<?, ?, ?>) config.configuration().routes().get("my-tasks")).form();
        return form.fields().stream()
                .filter(Collection.class::isInstance).map(field -> (Collection<?, ?, ?>) field)
                .filter(collection -> collection.oneToMany() != null && reference.equals(collection.oneToMany().getReferenceField(null)))
                .findFirst().orElseThrow();
    }
}
