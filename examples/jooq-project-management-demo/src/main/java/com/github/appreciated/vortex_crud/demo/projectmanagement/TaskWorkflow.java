package com.github.appreciated.vortex_crud.demo.projectmanagement;

import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.NotificationRecord;
import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.TaskRecord;
import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.WorkflowTransitionRecord;
import org.jooq.TableField;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.Tables.TASK;
import static com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.Tables.WORKFLOW_TRANSITION;

final class TaskWorkflow {
    private TaskWorkflow() {}

    static StateWorkflow<String, TaskRecord> define(
            VortexCrudDataStore<TableField<WorkflowTransitionRecord, ?>, WorkflowTransitionRecord> transitions,
            VortexCrudDataStore<TableField<NotificationRecord, ?>, NotificationRecord> notifications) {
        return StateWorkflow.<String, TaskRecord>builder()
                .transitionsWhen((from, to) -> definition(transitions, from, to).isPresent(), rule -> rule
                        .check(transition -> {
                            var check = definition(transitions, transition.from(), transition.to())
                                    .orElseThrow(() -> HookValidationException.forField(TASK.STATUS, "Task workflow changed. Reload the task."))
                                    .getCheckKey();
                            if ("assignee_required".equals(check) && transition.context().getAssigneeId() == null) {
                                throw HookValidationException.forField(TASK.ASSIGNEE_ID, "Assign the task before moving it.");
                            }
                        })
                        .action(transition -> {
                            var task = transition.context();
                            var action = definition(transitions, transition.from(), transition.to())
                                    .map(WorkflowTransitionRecord::getActionKey).orElse("");
                            if ("notify_assignee".equals(action) && task.getAssigneeId() != null) {
                                var notification = notifications.newInstance();
                                notification.setUserId(task.getAssigneeId());
                                notification.setTitle("Task moved: " + task.getTitle());
                                notification.setMessage("Status changed to " + transition.to().replace('_', ' ') + ".");
                                notification.setIsRead(0);
                                notification.setCreatedAt(LocalDateTime.now());
                                notifications.insertRecord(notification);
                            }
                        }))
                .build();
    }

    private static Optional<WorkflowTransitionRecord> definition(
            VortexCrudDataStore<TableField<WorkflowTransitionRecord, ?>, WorkflowTransitionRecord> store,
            String from, String to) {
        if (from == null || to == null) return Optional.empty();
        return store.getRecordsFromTableWhereFiltersEqual(List.of(
                new StaticRouteFilter<>(WORKFLOW_TRANSITION.ENTITY_TYPE, "task"),
                new StaticRouteFilter<>(WORKFLOW_TRANSITION.FROM_STATUS, from),
                new StaticRouteFilter<>(WORKFLOW_TRANSITION.TO_STATUS, to)), 0, 1).stream().findFirst();
    }
}
