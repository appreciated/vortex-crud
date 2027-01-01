package com.github.appreciated.vortex_forge.demo.projectmanagement;

import com.github.appreciated.vortex_forge.core.config.model.NotificationParameters;
import com.github.appreciated.vortex_forge.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.workflow.DynamicStateWorkflow;
import com.github.appreciated.vortex_forge.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_forge.core.workflow.StateWorkflow.Transition;
import com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.tables.records.NotificationRecord;
import com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.tables.records.TaskRecord;
import com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.tables.records.WorkflowTransitionRecord;
import org.jooq.TableField;

import java.time.LocalDateTime;

import static com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.Tables.TASK;
import static com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.Tables.WORKFLOW_TRANSITION;

final class TaskWorkflow {
    private TaskWorkflow() {}

    static StateWorkflow<String, TaskRecord> define(
            VortexDataStore<TableField<WorkflowTransitionRecord, ?>, WorkflowTransitionRecord> definitions,
            VortexDataStore<TableField<NotificationRecord, ?>, NotificationRecord> notifications) {
        return DynamicStateWorkflow.<String, TaskRecord, TableField<WorkflowTransitionRecord, ?>, WorkflowTransitionRecord>builder()
                .definitions(definitions)
                .scope(new StaticRouteFilter<>(WORKFLOW_TRANSITION.ENTITY_TYPE, "task"))
                .fromField(WORKFLOW_TRANSITION.FROM_STATUS)
                .toField(WORKFLOW_TRANSITION.TO_STATUS)
                .checkKey(WorkflowTransitionRecord::getCheckKey)
                .check("assignee_required", TaskWorkflow::requireAssignee)
                .actionKey(WorkflowTransitionRecord::getActionKey)
                .action("notify_assignee", transition -> notifyAssignee(transition, notifications))
                .build();
    }

    static String link(TaskRecord task) {
        return "/projects/" + task.getProjectId() + "/tasks/" + task.getId();
    }

    private static void requireAssignee(Transition<String, TaskRecord> transition) {
        if (transition.context().getAssigneeId() == null) {
            throw HookValidationException.forFieldKey(TASK.ASSIGNEE_ID, "route.tasks.errors.assignee-required");
        }
    }

    private static void notifyAssignee(Transition<String, TaskRecord> transition,
                                       VortexDataStore<TableField<NotificationRecord, ?>, NotificationRecord> notifications) {
        var task = transition.context();
        if (task.getAssigneeId() == null) return;
        var notification = notifications.newInstance();
        notification.setUserId(task.getAssigneeId());
        notification.setMessage("notification.task-moved." + transition.to());
        notification.setMessageParameters(NotificationParameters.of(task.getTitle()));
        notification.setLink(link(task));
        notification.setIsRead(0);
        notification.setCreatedAt(LocalDateTime.now());
        notifications.insertRecord(notification);
    }
}
