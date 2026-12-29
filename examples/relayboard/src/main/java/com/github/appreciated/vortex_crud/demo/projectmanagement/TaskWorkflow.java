package com.github.appreciated.vortex_crud.demo.projectmanagement;

import com.github.appreciated.vortex_crud.core.config.model.NotificationParameters;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.workflow.DynamicStateWorkflow;
import com.github.appreciated.vortex_crud.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_crud.core.workflow.StateWorkflow.Transition;
import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.NotificationRecord;
import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.TaskRecord;
import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.WorkflowTransitionRecord;
import org.jooq.TableField;

import java.time.LocalDateTime;

import static com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.Tables.TASK;
import static com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.Tables.WORKFLOW_TRANSITION;

final class TaskWorkflow {
    private TaskWorkflow() {}

    static StateWorkflow<String, TaskRecord> define(
            VortexCrudDataStore<TableField<WorkflowTransitionRecord, ?>, WorkflowTransitionRecord> definitions,
            VortexCrudDataStore<TableField<NotificationRecord, ?>, NotificationRecord> notifications) {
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

    private static void requireAssignee(Transition<String, TaskRecord> transition) {
        if (transition.context().getAssigneeId() == null) {
            throw HookValidationException.forFieldKey(TASK.ASSIGNEE_ID, "route.tasks.errors.assignee-required");
        }
    }

    private static void notifyAssignee(Transition<String, TaskRecord> transition,
                                       VortexCrudDataStore<TableField<NotificationRecord, ?>, NotificationRecord> notifications) {
        var task = transition.context();
        if (task.getAssigneeId() == null) return;
        var notification = notifications.newInstance();
        notification.setUserId(task.getAssigneeId());
        notification.setMessage("notification.task-moved." + transition.to());
        notification.setMessageParameters(NotificationParameters.of(task.getTitle()));
        notification.setIsRead(0);
        notification.setCreatedAt(LocalDateTime.now());
        notifications.insertRecord(notification);
    }
}
