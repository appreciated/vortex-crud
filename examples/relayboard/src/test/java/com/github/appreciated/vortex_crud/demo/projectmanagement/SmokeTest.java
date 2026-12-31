package com.github.appreciated.vortex_crud.demo.projectmanagement;

import java.util.Set;
import java.util.Locale;
import java.io.IOException;
import com.github.appreciated.vortex_crud.ui_test_base.SourceTexts;
import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.demo.projectmanagement.enums.ProjectStatus;
import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.TaskRecord;
import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.WorkflowTransitionRecord;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationConsistencyValidator;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationI18nValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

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
    private DSLContext dsl;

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
    @SuppressWarnings("unchecked")
    void anEditedWorkflowChecksAndActsWhenTheTaskStoreSaves() {
        var routes = configService.configuration().routes();
        var tasks = (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) routes.get("my-tasks").dataStoreInstance();
        var definitions = (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) routes.get("workflow").dataStoreInstance();
        var rule = (WorkflowTransitionRecord) definitions.getRecordsFromTableWhereColumnEquals(
                WORKFLOW_TRANSITION.FROM_STATUS, "todo", 0, 30).stream().map(WorkflowTransitionRecord.class::cast)
                .filter(record -> "in_progress".equals(record.getToStatus())).findFirst().orElseThrow();
        rule.setCheckKey("assignee_required");
        rule.setActionKey("notify_assignee");
        definitions.updateRecordById(rule);

        var task = (TaskRecord) tasks.newInstance();
        task.setTitle("Check workflow on save");
        task.setProjectId(1);
        task.setTaskNumber(900);
        task.setReporterId(1);
        task.setStatus("todo");
        tasks.insertRecord(task);
        task.setStatus("done");
        assertThrows(HookValidationException.class, () -> tasks.updateRecordById(task));
        task.setStatus("in_progress");
        var missingAssignee = assertThrows(HookValidationException.class, () -> tasks.updateRecordById(task));
        assertTrue(missingAssignee.getFieldErrors().containsKey(TASK.ASSIGNEE_ID));
        assertEquals("todo", ((TaskRecord) tasks.getRecordById(task.getId())).getStatus());

        task.setAssigneeId(1);
        tasks.updateRecordById(task);
        assertEquals("in_progress", ((TaskRecord) tasks.getRecordById(task.getId())).getStatus());
        var notifications = configService.configuration().notificationPanelConfiguration().dataStoreConfig().dataStoreInstance();
        assertEquals(1, notifications.getRecordsFromTable(0, 1000).stream()
                .map(com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.NotificationRecord.class::cast)
                .filter(notification -> "notification.task-moved.in_progress".equals(notification.getMessage())
                        && "[\"Check workflow on save\"]".equals(notification.getMessageParameters())).count());
    }

    @Test
    @SuppressWarnings("unchecked")
    void onlyAStoredStatusChangeCountsAsATransition() {
        var tasks = (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>)
                configService.configuration().routes().get("my-tasks").dataStoreInstance();
        assertTrue(tasks.isTransitionAllowed(TASK.STATUS, "todo", "in_progress"));
        assertFalse(tasks.isTransitionAllowed(TASK.STATUS, "todo", "done"));
        assertTrue(tasks.isTransitionAllowed(TASK.PRIORITY, "low", "high"));

        var task = (TaskRecord) tasks.newInstance();
        task.setTitle("Stale edit");
        task.setProjectId(1);
        task.setTaskNumber(901);
        task.setReporterId(1);
        task.setAssigneeId(1);
        task.setStatus("in_progress");
        tasks.insertRecord(task);
        assertDoesNotThrow(() -> tasks.updateRecordById(tasks.getRecordById(task.getId())));

        var stale = (TaskRecord) tasks.getRecordById(task.getId());
        var moved = (TaskRecord) tasks.getRecordById(task.getId());
        moved.setStatus("todo");
        tasks.updateRecordById(moved);
        stale.setTitle("Renamed from a stale form");
        assertThrows(HookValidationException.class, () -> tasks.updateRecordById(stale));

        var stored = (TaskRecord) tasks.getRecordById(task.getId());
        assertEquals("todo", stored.getStatus());
        assertEquals("Stale edit", stored.getTitle());
    }

    @Test
    void readsTheStoredStatusOfProjects() {
        assertEquals(List.of(ProjectStatus.ACTIVE), dsl.select(PROJECT.STATUS).from(PROJECT).where(PROJECT.CODE.eq("DEMO")).fetch(PROJECT.STATUS));
    }

    @Test
    void pagesAndEmailsHaveTexts() throws IOException {
        assertEquals(Set.of(), SourceTexts.missing("pm_i18n", Locale.ENGLISH, Locale.GERMAN));
    }
}
