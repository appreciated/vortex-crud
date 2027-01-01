package com.github.appreciated.vortex_forge.demo.projectmanagement;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.config.model.DynamicFieldsConfiguration;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.security.CurrentUser;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_forge.core.ui.actions.SingleEntityRouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.ConnectDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormSlideFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ChipCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.CommentsCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.tables.records.TaskRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqManyToMany;
import com.github.appreciated.vortex_forge.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqCollection;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormElement;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormRoute;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.util.List;
import java.util.Objects;

import static com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.Tables.*;

/** Form route definitions for Relayboard, separated from store and route wiring. */
final class RelayboardForms {

    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> projectForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> userForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> taskForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> milestoneForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> labelForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> customFieldDefinitionForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> sprintForm;

    @SuppressWarnings({"rawtypes", "unchecked"})
    RelayboardForms(CurrentUser currentUser,
                    DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> rolesConfig,
                    DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> projectConfig,
                    DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> projectMemberConfig,
                    DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> taskConfig,
                    DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> timeEntryConfig,
                    DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> attachmentConfig,
                    DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> taskCommentConfig,
                    DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> labelConfig,
                    DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> customFieldDefinitionConfig) {
        projectForm = JooqFormRoute.builder()
                .titleField(PROJECT.NAME)
                .fields(List.of(
                        JooqFormElement.of(PROJECT.NAME, "route.projects.labels.name").build(),
                        JooqFormElement.of(PROJECT.CODE, "route.projects.labels.code").helperText("route.projects.labels.code.helper").build(),
                        JooqFormElement.of(PROJECT.DESCRIPTION, "route.projects.labels.description").build(),
                        JooqFormElement.of(PROJECT.STATUS, "route.projects.labels.status").build(),
                        JooqFormElement.of(PROJECT.PRIORITY, "route.projects.labels.priority").build(),
                        JooqFormElement.of(PROJECT.START_DATE, "route.projects.labels.start_date").build(),
                        JooqFormElement.of(PROJECT.END_DATE, "route.projects.labels.end_date").build(),
                        JooqFormElement.of(PROJECT.PROGRESS_PERCENTAGE, "route.projects.labels.progress").build(),
                        JooqFormElement.of(PROJECT.COLOR, "route.projects.labels.color").build(),
                        JooqFormElement.of(PROJECT.PARENT_PROJECT_ID, "route.projects.labels.parent_project").build(),
                        JooqCollection.builder()
                                .label("route.projects.labels.subprojects")
                                .field(PROJECT.NAME)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(projectConfig)
                                .oneToMany(new JooqOneToMany(PROJECT.PARENT_PROJECT_ID))
                                .children(List.of(PROJECT.CODE, PROJECT.NAME, PROJECT.STATUS))
                                .form(JooqFormRoute.builder()
                                        .titleField(PROJECT.NAME)
                                        .fields(List.of(
                                                JooqFormElement.of(PROJECT.NAME, "route.projects.labels.name").build(),
                                                JooqFormElement.of(PROJECT.CODE, "route.projects.labels.code").build(),
                                                JooqFormElement.of(PROJECT.DESCRIPTION, "route.projects.labels.description").build(),
                                                JooqFormElement.of(PROJECT.STATUS, "route.projects.labels.status").build(),
                                                JooqFormElement.of(PROJECT.PRIORITY, "route.projects.labels.priority").build()
                                        ))
                                        .build())
                                .build(),
                        JooqCollection.builder()
                                .label("route.projects.labels.members")
                                .field(PROJECT_MEMBER.USER_ID)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(projectMemberConfig)
                                .oneToMany(new JooqOneToMany(PROJECT_MEMBER.PROJECT_ID))
                                .children(List.of(PROJECT_MEMBER.USER_ID, PROJECT_MEMBER.ROLE))
                                .form(JooqFormRoute.builder()
                                        .titleField(PROJECT_MEMBER.USER_ID)
                                        .fields(List.of(
                                                JooqFormElement.of(PROJECT_MEMBER.USER_ID, "route.project_members.labels.user").build(),
                                                JooqFormElement.of(PROJECT_MEMBER.ROLE, "route.project_members.labels.role").build()
                                        ))
                                        .build())
                                .build()))
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "project", PROJECT.CUSTOM_FIELDS))
                .build();

        userForm = JooqFormRoute.builder()
                .titleField(USERS.USERNAME)
                .fields(List.of(
                        JooqFormElement.of(USERS.USERNAME, "route.users.labels.username").build(),
                        JooqFormElement.of(USERS.PASSWORD_HASH, "route.users.labels.password").build(),
                        JooqCollection.builder()
                                .label("route.users.labels.roles")
                                .field(ROLES.NAME)
                                .listFactory(new ChipCollectionFactory<>(ROLES.NAME, null))
                                .dataStoreConfig(rolesConfig)
                                .manyToMany(new JooqManyToMany(USER_ROLES.USER_ID, USER_ROLES.ROLE_ID, ROLES.ID, USER_ROLES))
                                .children(List.of(ROLES.NAME))
                                .emptyMessage("route.users.labels.roles-empty-message")
                                .titleField(ROLES.NAME)
                                .build(),
                        JooqCollection.builder()
                                .label("route.users.labels.projects")
                                .field(PROJECT_MEMBER.PROJECT_ID)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(projectMemberConfig)
                                .oneToMany(new JooqOneToMany(PROJECT_MEMBER.USER_ID))
                                .children(List.of(PROJECT_MEMBER.PROJECT_ID, PROJECT_MEMBER.ROLE))
                                .form(JooqFormRoute.builder()
                                        .titleField(PROJECT_MEMBER.PROJECT_ID)
                                        .fields(List.of(
                                                JooqFormElement.of(PROJECT_MEMBER.PROJECT_ID, "route.project_members.labels.project").build(),
                                                JooqFormElement.of(PROJECT_MEMBER.ROLE, "route.project_members.labels.role").build()
                                        ))
                                        .build())
                                .build()))
                .build();

        taskForm = JooqFormRoute.builder()
                .titleField(TASK.TITLE)
                .dialogFactory(FormSlideFactory.docked())
                .fields(List.of(
                        JooqFormElement.of(TASK.TITLE, "route.tasks.labels.title").span(2).build(),
                        JooqFormElement.of(TASK.DESCRIPTION, "route.tasks.labels.description").span(2).build(),
                        JooqCollection.builder()
                                .span(2)
                                .label("route.tasks.labels.subtasks")
                                .field(TASK.TITLE)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(FormSlideFactory.docked())
                                .dataStoreConfig(taskConfig)
                                .oneToMany(new JooqOneToMany(TASK.PARENT_TASK_ID))
                                .children(List.of(TASK.TASK_NUMBER, TASK.TITLE, TASK.STATUS))
                                .form(JooqFormRoute.builder()
                                        .titleField(TASK.TITLE)
                                        .fields(List.of(
                                                JooqFormElement.of(TASK.TITLE, "route.tasks.labels.title").build(),
                                                JooqFormElement.of(TASK.DESCRIPTION, "route.tasks.labels.description").build(),
                                                JooqFormElement.of(TASK.ASSIGNEE_ID, "route.tasks.labels.assignee").build(),
                                                JooqFormElement.of(TASK.STATUS, "route.tasks.labels.status").build()
                                        ))
                                        .build())
                                .build(),
                        JooqCollection.builder()
                                .span(2)
                                .label("route.tasks.labels.time_entries")
                                .field(TIME_ENTRY.HOURS_SPENT)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(timeEntryConfig)
                                .oneToMany(new JooqOneToMany(TIME_ENTRY.TASK_ID))
                                .children(List.of(TIME_ENTRY.USER_ID, TIME_ENTRY.HOURS_SPENT, TIME_ENTRY.ENTRY_DATE))
                                .form(JooqFormRoute.builder()
                                        .titleField(TIME_ENTRY.HOURS_SPENT)
                                        .fields(List.of(
                                                JooqFormElement.of(TIME_ENTRY.HOURS_SPENT, "route.time_entries.labels.hours").build(),
                                                JooqFormElement.of(TIME_ENTRY.DESCRIPTION, "route.time_entries.labels.description").build(),
                                                JooqFormElement.of(TIME_ENTRY.ENTRY_DATE, "route.time_entries.labels.date").build(),
                                                JooqFormElement.of(TIME_ENTRY.USER_ID, "route.time_entries.labels.user").build()
                                        ))
                                        .build())
                                .build(),
                        JooqCollection.builder()
                                .span(2)
                                .label("route.tasks.labels.attachments")
                                .field(ATTACHMENT.NAME)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(attachmentConfig)
                                .oneToMany(new JooqOneToMany(ATTACHMENT.TASK_ID))
                                .children(List.of(ATTACHMENT.NAME, ATTACHMENT.UPLOADED_AT))
                                .form(JooqFormRoute.builder()
                                        .titleField(ATTACHMENT.NAME)
                                        .fields(List.of(
                                                JooqFormElement.of(ATTACHMENT.NAME, "route.attachments.labels.name").build(),
                                                JooqFormElement.of(ATTACHMENT.PATH, "route.attachments.labels.file").build(),
                                                JooqFormElement.of(ATTACHMENT.UPLOADER_ID, "route.project_members.labels.user").build()
                                        ))
                                        .build())
                                .build(),
                        JooqCollection.builder()
                                .span(2)
                                .label("route.tasks.labels.comments")
                                .field(TASK_COMMENT.CONTENT)
                                .listFactory(new CommentsCollectionFactory<>(TASK_COMMENT.CONTENT, TASK_COMMENT.AUTHOR_ID, TASK_COMMENT.CREATED_AT))
                                .dataStoreConfig(taskCommentConfig)
                                .oneToMany(new JooqOneToMany(TASK_COMMENT.TASK_ID))
                                .children(List.of(TASK_COMMENT.AUTHOR_ID, TASK_COMMENT.CONTENT))
                                .emptyMessage("route.tasks.labels.comments-empty-message")
                                .form(JooqFormRoute.builder()
                                        .titleField(TASK_COMMENT.CONTENT)
                                        .editableWhen(comment -> Objects.equals(comment.get(TASK_COMMENT.AUTHOR_ID), currentUser.id()))
                                        .fields(List.of(
                                                JooqFormElement.of(TASK_COMMENT.CONTENT, "route.tasks.labels.comment").build()))
                                        .build())
                                .build()))
                .contextFields(List.of(
                        JooqFormElement.of(TASK.STATUS, "route.tasks.labels.status").build(),
                        JooqFormElement.of(TASK.PRIORITY, "route.tasks.labels.priority").build(),
                        JooqFormElement.of(TASK.TASK_TYPE, "route.tasks.labels.task_type").build(),
                        JooqFormElement.of(TASK.ASSIGNEE_ID, "route.tasks.labels.assignee").build(),
                        JooqFormElement.of(TASK.PROJECT_ID, "route.tasks.labels.project").build(),
                        JooqFormElement.of(TASK.SPRINT_ID, "route.tasks.labels.sprint").build(),
                        JooqFormElement.of(TASK.MILESTONE_ID, "route.tasks.labels.milestone").build(),
                        JooqFormElement.of(TASK.PARENT_TASK_ID, "route.tasks.labels.parent_task").build(),
                        JooqFormElement.of(TASK.DUE_DATE, "route.tasks.labels.due_date").build(),
                        JooqFormElement.of(TASK.ESTIMATED_HOURS, "route.tasks.labels.estimated_hours").build(),
                        JooqCollection.builder()
                                .label("route.tasks.labels.labels")
                                .field(LABEL.NAME)
                                .listFactory(new ChipCollectionFactory<>(LABEL.NAME, LABEL.COLOR))
                                .dataStoreConfig(labelConfig)
                                .manyToMany(new JooqManyToMany(
                                        TASK_LABEL.TASK_ID,
                                        TASK_LABEL.LABEL_ID,
                                        LABEL.ID,
                                        TASK_LABEL))
                                .children(List.of(LABEL.NAME, LABEL.COLOR))
                                .emptyMessage("route.tasks.labels.labels-empty-message")
                                .titleField(LABEL.NAME)
                                .build()))
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "task", TASK.CUSTOM_FIELDS))
                .build();

        milestoneForm = JooqFormRoute.builder()
                .titleField(MILESTONE.TITLE)
                .fields(List.of(
                        JooqFormElement.of(MILESTONE.TITLE, "route.milestones.labels.title").build(),
                        JooqFormElement.of(MILESTONE.DESCRIPTION, "route.milestones.labels.description").build(),
                        JooqFormElement.of(MILESTONE.DUE_DATE, "route.milestones.labels.due_date").build(),
                        JooqFormElement.of(MILESTONE.COMPLETION_PERCENTAGE, "route.milestones.labels.completion").build()))
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "milestone", MILESTONE.CUSTOM_FIELDS))
                .build();

        labelForm = JooqFormRoute.builder()
                .titleField(LABEL.NAME)
                .fields(List.of(
                        JooqFormElement.of(LABEL.NAME, "route.labels.labels.name").build(),
                        JooqFormElement.of(LABEL.COLOR, "route.labels.labels.color").build(),
                        JooqFormElement.of(LABEL.DESCRIPTION, "route.labels.labels.description").build()))
                .build();

        customFieldDefinitionForm = JooqFormRoute.builder()
                .titleField(CUSTOM_FIELD_DEFINITION.FIELD_LABEL)
                .fields(List.of(
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE, "route.custom-fields.labels.entity_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_NAME, "route.custom-fields.labels.field_name").helperText("route.custom-fields.labels.field_name.helper").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_LABEL, "route.custom-fields.labels.field_label").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_TYPE, "route.custom-fields.labels.field_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_ORDER, "route.custom-fields.labels.field_order").helperText("route.custom-fields.labels.field_order.helper").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_REQUIRED, "route.custom-fields.labels.is_required").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.OPTIONS, "route.custom-fields.labels.options").helperText("route.custom-fields.labels.options.helper").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.DESCRIPTION, "route.custom-fields.labels.description").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_ACTIVE, "route.custom-fields.labels.is_active").build()))
                .build();

        sprintForm = JooqFormRoute.builder()
                .titleField(SPRINT.NAME)
                .fields(List.of(
                        JooqFormElement.of(SPRINT.NAME, "route.sprints.labels.name").build(),
                        JooqFormElement.of(SPRINT.GOAL, "route.sprints.labels.goal").build(),
                        JooqFormElement.of(SPRINT.START_DATE, "route.sprints.labels.start_date").build(),
                        JooqFormElement.of(SPRINT.END_DATE, "route.sprints.labels.end_date").build(),
                        JooqFormElement.of(SPRINT.STATUS, "route.sprints.labels.status").build()))
                .build();
    }

    private static RouteAction<TableField<?, ?>, TableRecord<?>> statusAction(String status, String label, ButtonVariant variant) {
        return SingleEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                .componentFactory(() -> {
                    Button button = new Button();
                    button.setText(button.getTranslation(label));
                    button.addThemeVariants(variant);
                    return button;
                })
                .handler(context -> context.updateSelected(TaskRecord.class, task -> task.setStatus(status)))
                .build();
    }

    private static DynamicFieldsConfiguration<TableRecord<?>, TableField<?, ?>, TableImpl<?>> dynamicFields(
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> definitionsConfig,
            String entityType,
            TableField<?, ?> storageField) {
        return DynamicFieldsConfiguration.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .definitionsDataStoreConfig(definitionsConfig)
                .entityType(entityType)
                .entityTypeField(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE)
                .fieldNameField(CUSTOM_FIELD_DEFINITION.FIELD_NAME)
                .fieldLabelField(CUSTOM_FIELD_DEFINITION.FIELD_LABEL)
                .fieldTypeField(CUSTOM_FIELD_DEFINITION.FIELD_TYPE)
                .optionsField(CUSTOM_FIELD_DEFINITION.OPTIONS)
                .requiredField(CUSTOM_FIELD_DEFINITION.IS_REQUIRED)
                .orderField(CUSTOM_FIELD_DEFINITION.FIELD_ORDER)
                .activeField(CUSTOM_FIELD_DEFINITION.IS_ACTIVE)
                .storageField(storageField)
                .build();
    }
}
