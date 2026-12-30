package com.github.appreciated.vortex_crud.demo.projectmanagement;

import com.github.appreciated.vortex_crud.core.config.model.I18nValidator;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.security.CurrentUser;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.file_provider.LocalFileResourceProvider;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.SingleEntityRouteAction;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.ConnectDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_crud.demo.projectmanagement.enums.Priority;
import com.github.appreciated.vortex_crud.demo.projectmanagement.enums.ProjectStatus;
import com.github.appreciated.vortex_crud.demo.projectmanagement.enums.SprintStatus;
import com.github.appreciated.vortex_crud.demo.projectmanagement.enums.TaskType;
import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.*;
import io.github.dr0idbot.vlucide.LucideIcon;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.jooq.service.JooqManyToMany;
import com.github.appreciated.vortex_crud.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.*;
import com.github.appreciated.vortex_crud.security.core.strategy.ClassBasedRoleResolutionStrategy;
import com.github.appreciated.vortex_crud.security.core.strategy.JoinTableRoleResolutionStrategy;
import com.github.appreciated.vortex_crud.security.core.view.LocalIdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.security.core.view.SignUpView;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.DSL;
import org.jooq.impl.TableImpl;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.Tables.*;

@Service
public class ProjectManagementConfiguration implements VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;
    private final VortexCrudTransactions transactions;
    private final CurrentUser currentUser;

    public ProjectManagementConfiguration(DSLContext dsl, VortexCrudTransactions transactions, CurrentUser currentUser) {
        this.dsl = dsl;
        this.currentUser = currentUser;
        this.transactions = transactions;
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

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        // Data Stores
        JooqDataStore<ProjectMemberRecord> projectMemberStore = new JooqDataStore<>(PROJECT_MEMBER.getRecordType(), dsl);
        JooqDataStore<ProjectRecord> projectStore = new JooqDataStore<>(PROJECT.getRecordType(), dsl, DataStoreHooks.<ProjectRecord>builder()
                .beforeCreate(project -> {
                    if (project.getOwnerId() == null) project.setOwnerId(currentUser.id());
                })
                .afterCreate(project -> addOwnerAsMember(project, projectMemberStore))
                .build());
        JooqDataStore<SprintRecord> sprintStore = new JooqDataStore<>(SPRINT.getRecordType(), dsl);
        JooqDataStore<UsersRecord> usersStore = new JooqDataStore<>(USERS.getRecordType(), dsl);
        JooqDataStore<NotificationRecord> notificationStore = new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl);

        // Notification Hooks
        DataStoreHooks<TaskRecord> taskHooks = DataStoreHooks.<TaskRecord>builder()
                .beforeCreate(this::completeNewTask)
                .beforeCreate(this::requirePlanOfOwnProject)
                .beforeUpdate(this::requirePlanOfOwnProject)
                .afterCreate(record -> {
                    try {
                        String title = record.get(TASK.TITLE);
                        Integer projectId = record.get(TASK.PROJECT_ID);
                        Integer assigneeId = record.get(TASK.ASSIGNEE_ID);
                        var project = dsl.selectFrom(PROJECT).where(PROJECT.ID.eq(projectId)).fetchOne();
                        if (project != null && assigneeId != null) {
                            var notif = dsl.newRecord(NOTIFICATION);
                            notif.setUserId(assigneeId);
                            notif.setMessage("notification.task-assigned");
                            notif.setMessageParameters(NotificationParameters.of(title, project.getName()));
                            notif.setIsRead(0);
                            notif.setCreatedAt(java.time.LocalDateTime.now());
                            notif.store();
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                })
                .build();

        var workflowTransitionStore = new JooqDataStore<>(WORKFLOW_TRANSITION.getRecordType(), dsl);
        var taskStore = JooqWorkflowDataStore.of(new JooqDataStore<>(TASK.getRecordType(), dsl, taskHooks),
                TASK.STATUS, TaskWorkflow.define(workflowTransitionStore, notificationStore), transactions);
        JooqDataStore<MilestoneRecord> milestoneStore = new JooqDataStore<>(MILESTONE.getRecordType(), dsl);
        JooqDataStore<LabelRecord> labelStore = new JooqDataStore<>(LABEL.getRecordType(), dsl);
        JooqDataStore<TaskCommentRecord> taskCommentStore = new JooqDataStore<>(TASK_COMMENT.getRecordType(), dsl, DataStoreHooks.<TaskCommentRecord>builder()
                .beforeCreate(comment -> {
                    comment.setAuthorId(currentUser.id());
                    comment.setCreatedAt(LocalDateTime.now());
                })
                .beforeUpdate(this::requireOwnComment)
                .beforeDelete(this::requireOwnComment)
                .build());
        JooqDataStore<TaskLabelRecord> taskLabelStore = new JooqDataStore<>(TASK_LABEL.getRecordType(), dsl);
        JooqDataStore<RolesRecord> rolesStore = new JooqDataStore<>(ROLES.getRecordType(), dsl);
        JooqDataStore<UserRolesRecord> userRolesStore = new JooqDataStore<>(USER_ROLES.getRecordType(), dsl);
        JooqDataStore<TimeEntryRecord> timeEntryStore = new JooqDataStore<>(TIME_ENTRY.getRecordType(), dsl, DataStoreHooks.<TimeEntryRecord>builder()
                .beforeCreate(entry -> {
                    if (entry.getUserId() == null) entry.setUserId(currentUser.id());
                })
                .build());
        JooqDataStore<AttachmentRecord> attachmentStore = new JooqDataStore<>(ATTACHMENT.getRecordType(), dsl, DataStoreHooks.<AttachmentRecord>builder()
                .beforeCreate(attachment -> {
                    if (attachment.getUploaderId() == null) attachment.setUploaderId(currentUser.id());
                    attachment.setUploadedAt(LocalDateTime.now());
                })
                .build());
        JooqDataStore<CustomFieldDefinitionRecord> customFieldDefinitionStore = new JooqDataStore<>(CUSTOM_FIELD_DEFINITION.getRecordType(), dsl);

        // Configs
        var usersConfig = JooqDataStoreConfig.of(USERS)
                .dataStoreInstance(usersStore)
                .fields(Map.of(
                        USERS.ID, JooqNumericIdField.builder().build(),
                        USERS.USERNAME, JooqEmailField.builder().required(true).build(),
                        USERS.PASSWORD_HASH, JooqPasswordField.builder().required(true).validators(List.of(I18nValidator.maxLength(72))).build(),
                        USERS.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var projectMemberConfig = JooqDataStoreConfig.of(PROJECT_MEMBER)
                .dataStoreInstance(projectMemberStore)
                .fields(Map.of(
                        PROJECT_MEMBER.ID, JooqNumericIdField.builder().build(),
                        PROJECT_MEMBER.PROJECT_ID, JooqReferenceField.builder().dataStore(projectStore).field(PROJECT_MEMBER.PROJECT_ID).searchField(PROJECT.NAME).children(List.of(PROJECT.NAME)).build(),
                        PROJECT_MEMBER.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(PROJECT_MEMBER.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        PROJECT_MEMBER.ROLE, JooqSelectField.builder().values("project-roles").build(),
                        PROJECT_MEMBER.JOINED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var projectConfig = JooqDataStoreConfig.of(PROJECT)
                .dataStoreInstance(projectStore)
                .fields(Map.ofEntries(
                        Map.entry(PROJECT.ID, JooqNumericIdField.builder().build()),
                        Map.entry(PROJECT.NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(200))).build()),
                        Map.entry(PROJECT.CODE, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(20))).build()),
                        Map.entry(PROJECT.DESCRIPTION, JooqTextAreaField.builder().validators(List.of(I18nValidator.maxLength(1000))).build()),
                        Map.entry(PROJECT.STATUS, JooqSelectField.builder().values("project-status").build()),
                        Map.entry(PROJECT.PRIORITY, JooqSelectField.builder().values("priority").build()),
                        Map.entry(PROJECT.START_DATE, JooqDateField.builder().build()),
                        Map.entry(PROJECT.END_DATE, JooqDateField.builder().build()),
                        Map.entry(PROJECT.OWNER_ID, JooqReferenceField.builder().dataStore(usersStore).field(PROJECT.OWNER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()),
                        Map.entry(PROJECT.PARENT_PROJECT_ID, JooqReferenceField.builder().dataStore(projectStore).field(PROJECT.PARENT_PROJECT_ID).searchField(PROJECT.NAME).children(List.of(PROJECT.NAME)).build()),
                        Map.entry(PROJECT.PROGRESS_PERCENTAGE, JooqIntegerField.builder().build()),
                        Map.entry(PROJECT.COLOR, JooqTextField.builder().validators(List.of(I18nValidator.maxLength(20))).build()),
                        Map.entry(PROJECT.IS_ARCHIVED, JooqCheckboxField.builder().build()),
                        Map.entry(PROJECT.CREATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(PROJECT.UPDATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(PROJECT.CUSTOM_FIELDS, JooqTextAreaField.builder().build())))
                .build();

        var sprintConfig = JooqDataStoreConfig.of(SPRINT)
                .dataStoreInstance(sprintStore)
                .fields(Map.of(
                        SPRINT.ID, JooqNumericIdField.builder().build(),
                        SPRINT.PROJECT_ID, JooqReferenceField.builder().dataStore(projectStore).field(SPRINT.PROJECT_ID).searchField(PROJECT.NAME).children(List.of(PROJECT.NAME)).build(),
                        SPRINT.NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(200))).build(),
                        SPRINT.GOAL, JooqTextAreaField.builder().validators(List.of(I18nValidator.maxLength(1000))).build(),
                        SPRINT.START_DATE, JooqDateField.builder().build(),
                        SPRINT.END_DATE, JooqDateField.builder().build(),
                        SPRINT.STATUS, JooqSelectField.builder().values("sprint-status").build(),
                        SPRINT.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var milestoneConfig = JooqDataStoreConfig.of(MILESTONE)
                .dataStoreInstance(milestoneStore)
                .fields(Map.of(
                        MILESTONE.ID, JooqNumericIdField.builder().build(),
                        MILESTONE.PROJECT_ID, JooqReferenceField.builder().dataStore(projectStore).field(MILESTONE.PROJECT_ID).searchField(PROJECT.NAME).children(List.of(PROJECT.NAME)).build(),
                        MILESTONE.TITLE, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(200))).build(),
                        MILESTONE.DESCRIPTION, JooqTextAreaField.builder().validators(List.of(I18nValidator.maxLength(1000))).build(),
                        MILESTONE.DUE_DATE, JooqDateField.builder().build(),
                        MILESTONE.STATUS, JooqTextField.builder().validators(List.of(I18nValidator.maxLength(50))).build(),
                        MILESTONE.COMPLETION_PERCENTAGE, JooqIntegerField.builder().build(),
                        MILESTONE.CREATED_AT, JooqDateTimePickerField.builder().build(),
                        MILESTONE.COMPLETED_AT, JooqDateTimePickerField.builder().build(),
                        MILESTONE.CUSTOM_FIELDS, JooqTextAreaField.builder().build()))
                .build();

        var taskConfig = JooqDataStoreConfig.of(TASK)
                .dataStoreInstance(taskStore)
                .fields(Map.ofEntries(
                        Map.entry(TASK.ID, JooqNumericIdField.builder().build()),
                        Map.entry(TASK.PROJECT_ID, JooqReferenceField.builder().dataStore(projectStore).field(TASK.PROJECT_ID).searchField(PROJECT.NAME).children(List.of(PROJECT.NAME)).build()),
                        Map.entry(TASK.MILESTONE_ID, JooqReferenceField.builder().dataStore(milestoneStore).field(TASK.MILESTONE_ID).searchField(MILESTONE.TITLE).children(List.of(MILESTONE.TITLE))
                                .dependsOn(TASK.PROJECT_ID).matching(MILESTONE.PROJECT_ID).build()),
                        Map.entry(TASK.SPRINT_ID, JooqReferenceField.builder().dataStore(sprintStore).field(TASK.SPRINT_ID).searchField(SPRINT.NAME).children(List.of(SPRINT.NAME))
                                .dependsOn(TASK.PROJECT_ID).matching(SPRINT.PROJECT_ID).build()),
                        Map.entry(TASK.PARENT_TASK_ID, JooqReferenceField.builder().dataStore(taskStore).field(TASK.PARENT_TASK_ID).searchField(TASK.TITLE).children(List.of(TASK.TITLE)).build()),
                        Map.entry(TASK.TASK_NUMBER, JooqIntegerField.builder().required(true).build()),
                        Map.entry(TASK.TITLE, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(300))).build()),
                        Map.entry(TASK.DESCRIPTION, JooqMarkDownField.builder().validators(List.of(I18nValidator.maxLength(2000))).build()),
                        Map.entry(TASK.TASK_TYPE, JooqSelectField.builder().values("task-type").build()),
                        Map.entry(TASK.STATUS, JooqSelectField.builder().values("workflow-status").build()),
                        Map.entry(TASK.PRIORITY, JooqSelectField.builder().values("priority").build()),
                        Map.entry(TASK.ASSIGNEE_ID, JooqReferenceField.builder().dataStore(usersStore).field(TASK.ASSIGNEE_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()),
                        Map.entry(TASK.REPORTER_ID, JooqReferenceField.builder().dataStore(usersStore).field(TASK.REPORTER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()),
                        Map.entry(TASK.ESTIMATED_HOURS, JooqDoubleField.builder().build()),
                        Map.entry(TASK.DUE_DATE, JooqDateField.builder().build()),
                        Map.entry(TASK.CREATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(TASK.UPDATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(TASK.CUSTOM_FIELDS, JooqTextAreaField.builder().build())))
                .build();

        var labelConfig = JooqDataStoreConfig.of(LABEL)
                .dataStoreInstance(labelStore)
                .fields(Map.of(
                        LABEL.ID, JooqNumericIdField.builder().build(),
                        LABEL.NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(50))).build(),
                        LABEL.COLOR, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(20))).build(),
                        LABEL.DESCRIPTION, JooqTextAreaField.builder().validators(List.of(I18nValidator.maxLength(500))).build(),
                        LABEL.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var taskCommentConfig = JooqDataStoreConfig.of(TASK_COMMENT)
                .dataStoreInstance(taskCommentStore)
                .fields(Map.of(
                        TASK_COMMENT.ID, JooqNumericIdField.builder().build(),
                        TASK_COMMENT.TASK_ID, JooqReferenceField.builder().dataStore(taskStore).field(TASK_COMMENT.TASK_ID).searchField(TASK.TITLE).children(List.of(TASK.TITLE)).build(),
                        TASK_COMMENT.AUTHOR_ID, JooqReferenceField.builder().dataStore(usersStore).field(TASK_COMMENT.AUTHOR_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        TASK_COMMENT.CONTENT, JooqTextAreaField.builder().required(true).validators(List.of(I18nValidator.maxLength(2000))).build(),
                        TASK_COMMENT.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var taskLabelConfig = JooqDataStoreConfig.of(TASK_LABEL)
                .dataStoreInstance(taskLabelStore)
                .fields(Map.of(
                        TASK_LABEL.ID, JooqNumericIdField.builder().build(),
                        TASK_LABEL.TASK_ID, JooqReferenceField.builder().dataStore(taskStore).field(TASK_LABEL.TASK_ID).searchField(TASK.TITLE).children(List.of(TASK.TITLE)).build(),
                        TASK_LABEL.LABEL_ID, JooqReferenceField.builder().dataStore(labelStore).field(TASK_LABEL.LABEL_ID).searchField(LABEL.NAME).children(List.of(LABEL.NAME)).build()))
                .build();

        var timeEntryConfig = JooqDataStoreConfig.of(TIME_ENTRY)
                .dataStoreInstance(timeEntryStore)
                .fields(Map.of(
                        TIME_ENTRY.ID, JooqNumericIdField.builder().build(),
                        TIME_ENTRY.TASK_ID, JooqReferenceField.builder().dataStore(taskStore).field(TIME_ENTRY.TASK_ID).searchField(TASK.TITLE).children(List.of(TASK.TITLE)).build(),
                        TIME_ENTRY.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(TIME_ENTRY.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        TIME_ENTRY.HOURS_SPENT, JooqDoubleField.builder().required(true).build(),
                        TIME_ENTRY.DESCRIPTION, JooqTextAreaField.builder().build(),
                        TIME_ENTRY.ENTRY_DATE, JooqDateField.builder().required(true).build(),
                        TIME_ENTRY.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var attachmentConfig = JooqDataStoreConfig.of(ATTACHMENT)
                .dataStoreInstance(attachmentStore)
                .fields(Map.of(
                        ATTACHMENT.ID, JooqNumericIdField.builder().build(),
                        ATTACHMENT.TASK_ID, JooqReferenceField.builder().dataStore(taskStore).field(ATTACHMENT.TASK_ID).searchField(TASK.TITLE).children(List.of(TASK.TITLE)).build(),
                        ATTACHMENT.UPLOADER_ID, JooqReferenceField.builder().dataStore(usersStore).field(ATTACHMENT.UPLOADER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        ATTACHMENT.NAME, JooqTextField.builder().required(true).build(),
                        ATTACHMENT.PATH, JooqFileField.builder().resourceProvider(new LocalFileResourceProvider("attachments")).required(true).build(),
                        ATTACHMENT.UPLOADED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var customFieldDefinitionConfig = JooqDataStoreConfig.of(CUSTOM_FIELD_DEFINITION)
                .dataStoreInstance(customFieldDefinitionStore)
                .fields(Map.ofEntries(
                        Map.entry(CUSTOM_FIELD_DEFINITION.ID, JooqNumericIdField.builder().build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE, JooqSelectField.builder().values("custom-field-entity-type").required(true).build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.FIELD_NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(100))).build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.FIELD_LABEL, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(100))).build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.FIELD_TYPE, JooqSelectField.builder().values("custom-field-type").required(true).build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.FIELD_ORDER, JooqIntegerField.builder().build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.IS_REQUIRED, JooqCheckboxField.builder().build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.OPTIONS, JooqTextAreaField.builder().build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.DESCRIPTION, JooqTextAreaField.builder().build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.IS_ACTIVE, JooqCheckboxField.builder().build())))
                .build();

        var workflowTransitionConfig = JooqDataStoreConfig.of(WORKFLOW_TRANSITION)
                .dataStoreInstance(workflowTransitionStore)
                .fields(Map.of(
                        WORKFLOW_TRANSITION.ID, JooqNumericIdField.builder().build(),
                        WORKFLOW_TRANSITION.ENTITY_TYPE, JooqSelectField.builder().values("custom-field-entity-type").required(true).build(),
                        WORKFLOW_TRANSITION.FROM_STATUS, JooqSelectField.builder().values("workflow-status").required(true).build(),
                        WORKFLOW_TRANSITION.TO_STATUS, JooqSelectField.builder().values("workflow-status").required(true).build(),
                        WORKFLOW_TRANSITION.CHECK_KEY, JooqSelectField.builder().values("workflow-check").build(),
                        WORKFLOW_TRANSITION.ACTION_KEY, JooqSelectField.builder().values("workflow-action").build(),
                        WORKFLOW_TRANSITION.DESCRIPTION, JooqTextAreaField.builder().build()))
                .build();

        var notificationConfig = JooqDataStoreConfig.of(NOTIFICATION)
                .dataStoreInstance(notificationStore)
                .fields(Map.of(
                        NOTIFICATION.ID, JooqNumericIdField.builder().build(),
                        NOTIFICATION.MESSAGE, JooqTextField.builder().build(),
                        NOTIFICATION.MESSAGE_PARAMETERS, JooqTextAreaField.builder().build(),
                        NOTIFICATION.LINK, JooqTextField.builder().build(),
                        NOTIFICATION.IS_READ, JooqCheckboxField.builder().build(),
                        NOTIFICATION.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        // Project Form Configuration
        var projectForm = JooqFormRoute.builder()
                .titleField(PROJECT.NAME)
                .fields(List.of(
                        JooqFormElement.of(PROJECT.NAME, "route.projects.labels.name").build(),
                        JooqFormElement.of(PROJECT.CODE, "route.projects.labels.code").build(),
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

        // User Form Configuration
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> userForm = JooqFormRoute.builder()
                .titleField(USERS.USERNAME)
                .fields(List.of(
                        JooqFormElement.of(USERS.USERNAME, "route.users.labels.username").build(),
                        JooqFormElement.of(USERS.PASSWORD_HASH, "route.users.labels.password").build(),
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

        // Task Form Configuration
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> taskForm = JooqFormRoute.builder()
                .titleField(TASK.TITLE)
                .actions(List.of(
                        statusAction("in_progress", "route.tasks.actions.start", ButtonVariant.LUMO_CONTRAST),
                        statusAction("in_review", "route.tasks.actions.review", ButtonVariant.LUMO_CONTRAST),
                        statusAction("done", "route.tasks.actions.done", ButtonVariant.LUMO_SUCCESS)))
                .fields(List.of(
                        JooqFormElement.of(TASK.TITLE, "route.tasks.labels.title").build(),
                        JooqFormElement.of(TASK.PROJECT_ID, "route.tasks.labels.project").build(),
                        JooqFormElement.of(TASK.DESCRIPTION, "route.tasks.labels.description").build(),
                        JooqFormElement.of(TASK.TASK_TYPE, "route.tasks.labels.task_type").build(),
                        JooqFormElement.of(TASK.STATUS, "route.tasks.labels.status").build(),
                        JooqFormElement.of(TASK.PRIORITY, "route.tasks.labels.priority").build(),
                        JooqFormElement.of(TASK.ASSIGNEE_ID, "route.tasks.labels.assignee").build(),
                        JooqFormElement.of(TASK.ESTIMATED_HOURS, "route.tasks.labels.estimated_hours").build(),
                        JooqFormElement.of(TASK.DUE_DATE, "route.tasks.labels.due_date").build(),
                        JooqFormElement.of(TASK.PARENT_TASK_ID, "route.tasks.labels.parent_task").build(),
                        JooqFormElement.of(TASK.MILESTONE_ID, "route.tasks.labels.milestone").build(),
                        JooqFormElement.of(TASK.SPRINT_ID, "route.tasks.labels.sprint").build(),
                        JooqCollection.builder()
                                .label("route.tasks.labels.subtasks")
                                .field(TASK.TITLE)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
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
                                .label("route.tasks.labels.comments")
                                .field(TASK_COMMENT.CONTENT)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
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
                                .build(),
                        JooqCollection.builder()
                                .label("route.tasks.labels.labels")
                                .field(LABEL.NAME)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new ConnectDialogFactory<>())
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

        // Milestone Form Configuration
        var milestoneForm = JooqFormRoute.builder()
                .titleField(MILESTONE.TITLE)
                .fields(List.of(
                        JooqFormElement.of(MILESTONE.TITLE, "route.milestones.labels.title").build(),
                        JooqFormElement.of(MILESTONE.DESCRIPTION, "route.milestones.labels.description").build(),
                        JooqFormElement.of(MILESTONE.DUE_DATE, "route.milestones.labels.due_date").build(),
                        JooqFormElement.of(MILESTONE.COMPLETION_PERCENTAGE, "route.milestones.labels.completion").build()))
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "milestone", MILESTONE.CUSTOM_FIELDS))
                .build();

        // Label Form Configuration
        var labelForm = JooqFormRoute.builder()
                .titleField(LABEL.NAME)
                .fields(List.of(
                        JooqFormElement.of(LABEL.NAME, "route.labels.labels.name").build(),
                        JooqFormElement.of(LABEL.COLOR, "route.labels.labels.color").build(),
                        JooqFormElement.of(LABEL.DESCRIPTION, "route.labels.labels.description").build()))
                .build();

        // Custom Field Definition Form Configuration
        var customFieldDefinitionForm = JooqFormRoute.builder()
                .titleField(CUSTOM_FIELD_DEFINITION.FIELD_LABEL)
                .fields(List.of(
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE, "route.custom-fields.labels.entity_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_NAME, "route.custom-fields.labels.field_name").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_LABEL, "route.custom-fields.labels.field_label").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_TYPE, "route.custom-fields.labels.field_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_ORDER, "route.custom-fields.labels.field_order").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_REQUIRED, "route.custom-fields.labels.is_required").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.OPTIONS, "route.custom-fields.labels.options").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.DESCRIPTION, "route.custom-fields.labels.description").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_ACTIVE, "route.custom-fields.labels.is_active").build()))
                .build();

        // Sprint Form Configuration
        var sprintForm = JooqFormRoute.builder()
                .titleField(SPRINT.NAME)
                .fields(List.of(
                        JooqFormElement.of(SPRINT.NAME, "route.sprints.labels.name").build(),
                        JooqFormElement.of(SPRINT.GOAL, "route.sprints.labels.goal").build(),
                        JooqFormElement.of(SPRINT.START_DATE, "route.sprints.labels.start_date").build(),
                        JooqFormElement.of(SPRINT.END_DATE, "route.sprints.labels.end_date").build(),
                        JooqFormElement.of(SPRINT.STATUS, "route.sprints.labels.status").build()))
                .build();

        var projectTasksRoute = JooqKanbanRoute.builder()
                .parentRouteName("projects")
                .parentRouteField(TASK.PROJECT_ID)
                .dataStoreConfig(taskConfig)
                .iconFactory(LucideIcon.SQUARE_KANBAN::create)
                .title("route.tasks.title")
                .titleField(TASK.TITLE)
                .descriptionField(TASK.DESCRIPTION)
                .columnField(TASK.STATUS)
                .searchField(TASK.TITLE)
                .writeRoles(List.of("admin", "manager", "developer"))
                .form(taskForm)
                .build();

        var projectSprintsRoute = JooqListRoute.builder()
                .parentRouteName("projects")
                .parentRouteField(SPRINT.PROJECT_ID)
                .dataStoreConfig(sprintConfig)
                .iconFactory(LucideIcon.REPEAT::create)
                .title("route.sprints.title")
                .searchField(SPRINT.NAME)
                .columns(List.of(
                        JooqFormElement.of(SPRINT.NAME, "route.sprints.labels.name").build(),
                        JooqFormElement.of(SPRINT.START_DATE, "route.sprints.labels.start_date").build(),
                        JooqFormElement.of(SPRINT.END_DATE, "route.sprints.labels.end_date").build(),
                        JooqFormElement.of(SPRINT.STATUS, "route.sprints.labels.status").build()))
                .form(sprintForm)
                .build();

        var projectMilestonesRoute = JooqListRoute.builder()
                .parentRouteName("projects")
                .parentRouteField(MILESTONE.PROJECT_ID)
                .dataStoreConfig(milestoneConfig)
                .iconFactory(LucideIcon.FLAG::create)
                .title("route.milestones.title")
                .searchField(MILESTONE.TITLE)
                .columns(List.of(
                        JooqFormElement.of(MILESTONE.TITLE, "route.milestones.labels.title").build(),
                        JooqFormElement.of(MILESTONE.DUE_DATE, "route.milestones.labels.due_date").build(),
                        JooqFormElement.of(MILESTONE.COMPLETION_PERCENTAGE, "route.milestones.labels.completion").build()))
                .form(milestoneForm)
                .build();

        var projectStoryMapRoute = JooqStoryMapRoute.builder()
                .dataStoreConfig(taskConfig)
                .title("route.story-map.title")
                .iconFactory(LucideIcon.LAYOUT_GRID::create)
                .titleField(TASK.TITLE)
                .descriptionField(TASK.DESCRIPTION)
                .badgeField(TASK.STATUS)
                .searchField(TASK.TITLE)
                .backboneDataStoreConfig(milestoneConfig)
                .backboneTitleField(MILESTONE.TITLE)
                .columnField(TASK.MILESTONE_ID)
                .sliceDataStoreConfig(sprintConfig)
                .sliceTitleField(SPRINT.NAME)
                .rowField(TASK.SPRINT_ID)
                .parentRouteName("projects")
                .parentField(TASK.PROJECT_ID)
                .backboneParentField(MILESTONE.PROJECT_ID)
                .sliceParentField(SPRINT.PROJECT_ID)
                .form(taskForm)
                .build();

        var projectTaskTreeRoute = JooqTreeGridRoute.builder()
                .dataStoreConfig(taskConfig)
                .title("route.task-tree.title")
                .iconFactory(LucideIcon.LIST_TREE::create)
                .parentField(TASK.PARENT_TASK_ID)
                .searchField(TASK.TITLE)
                .parentRouteName("projects")
                .parentRouteField(TASK.PROJECT_ID)
                .columns(List.of(
                        JooqFormElement.of(TASK.TITLE, "route.tasks.labels.title").build(),
                        JooqFormElement.of(TASK.TASK_TYPE, "route.tasks.labels.task_type").build(),
                        JooqFormElement.of(TASK.STATUS, "route.tasks.labels.status").build(),
                        JooqFormElement.of(TASK.PRIORITY, "route.tasks.labels.priority").build(),
                        JooqFormElement.of(TASK.DUE_DATE, "route.tasks.labels.due_date").build()))
                .writeRoles(List.of("admin", "manager", "developer"))
                .form(taskForm)
                .build();

        // Routes Configuration
        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();

        routes.put("my-tasks", JooqKanbanRoute.builder()
                .defaultRoute(true)
                .iconFactory(LucideIcon.KANBAN::create)
                .dataStoreConfig(taskConfig)
                .title("route.my-tasks.title")
                .titleField(TASK.TITLE)
                .descriptionField(TASK.DESCRIPTION)
                .columnField(TASK.STATUS)
                .searchField(TASK.TITLE)
                .filter(DynamicRouteFilter.<TableField<?, ?>>builder()
                        .field(TASK.ASSIGNEE_ID)
                        .valueProvider(currentUser::id)
                        .build())
                .form(taskForm)
                .build());

        routes.put("search", SearchRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .title("route.search.title")
                .iconFactory(LucideIcon.SEARCH::create)
                .hiddenInMenu(true)  // Only accessible via search panel
                .build());

        LinkedHashMap<String, RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> projectChildRoutes = new LinkedHashMap<>();
        projectChildRoutes.put("tasks", projectTasksRoute);
        projectChildRoutes.put("story-map", projectStoryMapRoute);
        projectChildRoutes.put("task-tree", projectTaskTreeRoute);
        projectChildRoutes.put("sprints", projectSprintsRoute);
        projectChildRoutes.put("milestones", projectMilestonesRoute);
        projectChildRoutes.put("edit", projectForm
                .withTitle("route.projects.edit")
                .withIconFactory(LucideIcon.PENCIL::create));

        routes.put("projects", JooqGridRoute.builder()
                .dataStoreConfig(projectConfig)
                .iconFactory(LucideIcon.LAYERS::create)
                .title("route.projects.title")
                .titleField(PROJECT.NAME)
                .descriptionField(PROJECT.DESCRIPTION)
                .writeRoles(List.of("admin", "owner"))
                .form(CustomViewFactoryRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .dataStoreConfig(projectConfig)
                        .viewFactory(record -> new ProjectView((ProjectRecord) record, dsl))
                        .title("route.projects.title")
                        .titleField(PROJECT.NAME)
                        .scopedSidebar(true)
                        .routes(projectChildRoutes)
                        .form(projectForm.withWriteRoles(List.of("admin", "manager")))
                        .build())
                .build());

        routes.put("my-projects", JooqListRoute.builder()
                .dataStoreConfig(projectConfig)
                .iconFactory(LucideIcon.FOLDER_KANBAN::create)
                .title("route.my-projects.title")
                .searchField(PROJECT.NAME)
                .columns(List.of(
                        JooqFormElement.of(PROJECT.NAME, "route.projects.labels.name").build(),
                        JooqFormElement.of(PROJECT.STATUS, "route.projects.labels.status").build(),
                        JooqFormElement.of(PROJECT.PRIORITY, "route.projects.labels.priority").build(),
                        JooqFormElement.of(PROJECT.END_DATE, "route.projects.labels.end_date").build()))
                .filter(DynamicRouteFilter.<TableField<?, ?>>builder()
                        .field(PROJECT.OWNER_ID)
                        .valueProvider(currentUser::id)
                        .build())
                .form(projectForm)
                .build());

        routes.put("project-hierarchy", JooqTreeGridRoute.builder()
                .dataStoreConfig(projectConfig)
                .iconFactory(LucideIcon.NETWORK::create)
                .title("route.project-hierarchy.title")
                .parentField(PROJECT.PARENT_PROJECT_ID)
                .searchField(PROJECT.NAME)
                .columns(List.of(
                        JooqFormElement.of(PROJECT.NAME, "route.projects.labels.name").build(),
                        JooqFormElement.of(PROJECT.CODE, "route.projects.labels.code").build(),
                        JooqFormElement.of(PROJECT.STATUS, "route.projects.labels.status").build(),
                        JooqFormElement.of(PROJECT.PRIORITY, "route.projects.labels.priority").build(),
                        JooqFormElement.of(PROJECT.PROGRESS_PERCENTAGE, "route.projects.labels.progress").build()))
                .writeRoles(List.of("admin", "owner"))
                .form(projectForm)
                .build());

        routes.put("shopper-journey", ShopperJourney.route(dsl));
        routes.put("story-map", JooqStoryMapRoute.builder()
                .dataStoreConfig(taskConfig)
                .iconFactory(LucideIcon.LAYOUT_GRID::create)
                .title("route.story-map.title")
                .hiddenInMenu(true)
                .titleField(TASK.TITLE)
                .descriptionField(TASK.DESCRIPTION)
                .badgeField(TASK.STATUS)
                .searchField(TASK.TITLE)
                .backboneDataStoreConfig(milestoneConfig)
                .backboneTitleField(MILESTONE.TITLE)
                .columnField(TASK.MILESTONE_ID)
                .sliceDataStoreConfig(sprintConfig)
                .sliceTitleField(SPRINT.NAME)
                .rowField(TASK.SPRINT_ID)
                .form(taskForm)
                .build());

        routes.put("task-tree", JooqTreeGridRoute.builder()
                .dataStoreConfig(taskConfig)
                .iconFactory(LucideIcon.LIST_TREE::create)
                .title("route.task-tree.title")
                .hiddenInMenu(true)
                .parentField(TASK.PARENT_TASK_ID)
                .searchField(TASK.TITLE)
                .columns(List.of(
                        JooqFormElement.of(TASK.TITLE, "route.tasks.labels.title").build(),
                        JooqFormElement.of(TASK.TASK_TYPE, "route.tasks.labels.task_type").build(),
                        JooqFormElement.of(TASK.STATUS, "route.tasks.labels.status").build(),
                        JooqFormElement.of(TASK.PRIORITY, "route.tasks.labels.priority").build(),
                        JooqFormElement.of(TASK.DUE_DATE, "route.tasks.labels.due_date").build()))
                .writeRoles(List.of("admin", "manager", "developer"))
                .form(taskForm)
                .build());

        var labelsRoute = JooqListRoute.builder()
                .dataStoreConfig(labelConfig)
                .iconFactory(LucideIcon.TAGS::create)
                .title("route.labels.title")
                .searchField(LABEL.NAME)
                .columns(List.of(
                        JooqFormElement.of(LABEL.NAME, "route.labels.labels.name").build(),
                        JooqFormElement.of(LABEL.COLOR, "route.labels.labels.color").build(),
                        JooqFormElement.of(LABEL.DESCRIPTION, "route.labels.labels.description").build()))
                .writeRoles(List.of("admin", "manager"))
                .form(labelForm)
                .build();

        var workflowRoute = JooqListRoute.builder()
                .dataStoreConfig(workflowTransitionConfig)
                .iconFactory(LucideIcon.GIT_BRANCH::create)
                .title("route.workflow.title")
                .searchField(WORKFLOW_TRANSITION.FROM_STATUS)
                .columns(List.of(
                        JooqFormElement.of(WORKFLOW_TRANSITION.ENTITY_TYPE, "route.workflow.labels.entity_type").build(),
                        JooqFormElement.of(WORKFLOW_TRANSITION.FROM_STATUS, "route.workflow.labels.from_status").build(),
                        JooqFormElement.of(WORKFLOW_TRANSITION.TO_STATUS, "route.workflow.labels.to_status").build(),
                        JooqFormElement.of(WORKFLOW_TRANSITION.CHECK_KEY, "route.workflow.labels.check").build(),
                        JooqFormElement.of(WORKFLOW_TRANSITION.ACTION_KEY, "route.workflow.labels.action").build(),
                        JooqFormElement.of(WORKFLOW_TRANSITION.DESCRIPTION, "route.workflow.labels.description").build()))
                .writeRoles(List.of("admin"))
                .form(JooqFormRoute.builder()
                        .titleField(WORKFLOW_TRANSITION.FROM_STATUS)
                        .fields(List.of(
                                JooqFormElement.of(WORKFLOW_TRANSITION.ENTITY_TYPE, "route.workflow.labels.entity_type").build(),
                                JooqFormElement.of(WORKFLOW_TRANSITION.FROM_STATUS, "route.workflow.labels.from_status").build(),
                                JooqFormElement.of(WORKFLOW_TRANSITION.TO_STATUS, "route.workflow.labels.to_status").build(),
                                JooqFormElement.of(WORKFLOW_TRANSITION.CHECK_KEY, "route.workflow.labels.check").build(),
                                JooqFormElement.of(WORKFLOW_TRANSITION.ACTION_KEY, "route.workflow.labels.action").build(),
                                JooqFormElement.of(WORKFLOW_TRANSITION.DESCRIPTION, "route.workflow.labels.description").build()))
                        .build())
                .build();

        var customFieldsRoute = JooqListRoute.builder()
                .dataStoreConfig(customFieldDefinitionConfig)
                .iconFactory(LucideIcon.SLIDERS_HORIZONTAL::create)
                .title("route.custom-fields.title")
                .searchField(CUSTOM_FIELD_DEFINITION.FIELD_LABEL)
                .columns(List.of(
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE, "route.custom-fields.labels.entity_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_LABEL, "route.custom-fields.labels.field_label").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_TYPE, "route.custom-fields.labels.field_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_ACTIVE, "route.custom-fields.labels.is_active").build()))
                .writeRoles(List.of("admin"))
                .form(customFieldDefinitionForm)
                .build();

        LinkedHashMap<String, RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> settingsRoutes = new LinkedHashMap<>();
        settingsRoutes.put("labels", labelsRoute);
        settingsRoutes.put("workflow", workflowRoute);
        settingsRoutes.put("custom-fields", customFieldsRoute);

        routes.put("settings", SubmenuRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(labelConfig)
                .iconFactory(LucideIcon.SETTINGS::create)
                .title("route.settings.title")
                .routes(settingsRoutes)
                .build());

        routes.put("labels", JooqListRoute.builder()
                .dataStoreConfig(labelConfig)
                .iconFactory(LucideIcon.TAGS::create)
                .title("route.labels.title")
                .hiddenInMenu(true)
                .searchField(LABEL.NAME)
                .columns(List.of(
                        JooqFormElement.of(LABEL.NAME, "route.labels.labels.name").build(),
                        JooqFormElement.of(LABEL.COLOR, "route.labels.labels.color").build(),
                        JooqFormElement.of(LABEL.DESCRIPTION, "route.labels.labels.description").build()))
                .writeRoles(List.of("admin", "manager"))
                .form(labelForm)
                .build());

        routes.put("workflow", JooqListRoute.builder()
                .dataStoreConfig(workflowTransitionConfig)
                .iconFactory(LucideIcon.GIT_BRANCH::create)
                .title("route.workflow.title")
                .hiddenInMenu(true)
                .searchField(WORKFLOW_TRANSITION.FROM_STATUS)
                .columns(List.of(
                        JooqFormElement.of(WORKFLOW_TRANSITION.ENTITY_TYPE, "route.workflow.labels.entity_type").build(),
                        JooqFormElement.of(WORKFLOW_TRANSITION.FROM_STATUS, "route.workflow.labels.from_status").build(),
                        JooqFormElement.of(WORKFLOW_TRANSITION.TO_STATUS, "route.workflow.labels.to_status").build(),
                        JooqFormElement.of(WORKFLOW_TRANSITION.CHECK_KEY, "route.workflow.labels.check").build(),
                        JooqFormElement.of(WORKFLOW_TRANSITION.ACTION_KEY, "route.workflow.labels.action").build(),
                        JooqFormElement.of(WORKFLOW_TRANSITION.DESCRIPTION, "route.workflow.labels.description").build()))
                .writeRoles(List.of("admin"))
                .form(JooqFormRoute.builder()
                        .titleField(WORKFLOW_TRANSITION.FROM_STATUS)
                        .fields(List.of(
                                JooqFormElement.of(WORKFLOW_TRANSITION.ENTITY_TYPE, "route.workflow.labels.entity_type").build(),
                                JooqFormElement.of(WORKFLOW_TRANSITION.FROM_STATUS, "route.workflow.labels.from_status").build(),
                                JooqFormElement.of(WORKFLOW_TRANSITION.TO_STATUS, "route.workflow.labels.to_status").build(),
                                JooqFormElement.of(WORKFLOW_TRANSITION.CHECK_KEY, "route.workflow.labels.check").build(),
                                JooqFormElement.of(WORKFLOW_TRANSITION.ACTION_KEY, "route.workflow.labels.action").build(),
                                JooqFormElement.of(WORKFLOW_TRANSITION.DESCRIPTION, "route.workflow.labels.description").build()))
                        .build())
                .build());

        routes.put("custom-fields", JooqListRoute.builder()
                .dataStoreConfig(customFieldDefinitionConfig)
                .iconFactory(LucideIcon.SLIDERS_HORIZONTAL::create)
                .title("route.custom-fields.title")
                .hiddenInMenu(true)
                .searchField(CUSTOM_FIELD_DEFINITION.FIELD_LABEL)
                .columns(List.of(
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE, "route.custom-fields.labels.entity_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_LABEL, "route.custom-fields.labels.field_label").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_TYPE, "route.custom-fields.labels.field_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_ACTIVE, "route.custom-fields.labels.is_active").build()))
                .writeRoles(List.of("admin"))
                .form(customFieldDefinitionForm)
                .build());

        routes.put("users", JooqGridRoute.builder()
                .dataStoreConfig(usersConfig)
                .iconFactory(LucideIcon.USERS::create)
                .title("route.users.title")
                .titleField(USERS.USERNAME)
                .hiddenInMenu(true)  // Hidden from menu - only accessible by admins for managing user permissions
                .writeRoles(List.of("admin"))
                .form(userForm)
                .build());

        routes.put("profile", JooqSingleFormRoute.builder()
                .iconFactory(LucideIcon.USER::create)
                .dataStoreConfig(usersConfig)
                .title("route.profile.title")
                .hiddenInMenu(true)  // Only accessible via global action (app bar)
                .entityFilterField(USERS.ID)
                .entityFilterValueProvider(currentUser::id)
                .titleField(USERS.USERNAME)
                .fields(List.of(
                        JooqFormElement.of(USERS.USERNAME, "route.profile.labels.username").readOnly(true).build(),
                        JooqFormElement.of(USERS.PASSWORD_HASH, "route.profile.labels.password").build(),
                        JooqFormElement.of(USERS.CREATED_AT, "route.profile.labels.created_at").readOnly(true).build()))
                .build());

        // Select Options
        var projectStatuses = Selects.fromEnum(ProjectStatus.class, "selects.project-status");
        var taskTypes = Selects.fromEnum(TaskType.class, "selects.task-type");
        var priorities = Selects.fromEnum(Priority.class, "selects.priority");
        var sprintStatuses = Selects.fromEnum(SprintStatus.class, "selects.sprint-status");

        LinkedHashMap<String, String> workflowStatuses = new LinkedHashMap<>();
        workflowStatuses.put("todo", "selects.task-status.todo");
        workflowStatuses.put("in_progress", "selects.task-status.in_progress");
        workflowStatuses.put("in_review", "selects.task-status.in_review");
        workflowStatuses.put("done", "selects.task-status.done");
        workflowStatuses.put("blocked", "selects.task-status.blocked");
        LinkedHashMap<String, String> workflowChecks = new LinkedHashMap<>();
        workflowChecks.put("none", "workflow.none");
        workflowChecks.put("assignee_required", "workflow.assignee-required");
        LinkedHashMap<String, String> workflowActions = new LinkedHashMap<>();
        workflowActions.put("none", "workflow.none");
        workflowActions.put("notify_assignee", "workflow.notify-assignee");

        LinkedHashMap<String, String> customFieldEntityTypes = new LinkedHashMap<>();
        customFieldEntityTypes.put("project", "selects.custom-field-entity-type.project");
        customFieldEntityTypes.put("task", "selects.custom-field-entity-type.task");
        customFieldEntityTypes.put("milestone", "selects.custom-field-entity-type.milestone");

        LinkedHashMap<String, String> customFieldTypes = new LinkedHashMap<>();
        customFieldTypes.put("text", "selects.custom-field-type.text");
        customFieldTypes.put("number", "selects.custom-field-type.number");
        customFieldTypes.put("date", "selects.custom-field-type.date");
        customFieldTypes.put("select", "selects.custom-field-type.select");
        customFieldTypes.put("multiselect", "selects.custom-field-type.multiselect");
        customFieldTypes.put("checkbox", "selects.custom-field-type.checkbox");

        LinkedHashMap<String, String> projectRoles = new LinkedHashMap<>();
        projectRoles.put("owner", "selects.project-roles.owner");
        projectRoles.put("admin", "selects.project-roles.admin");
        projectRoles.put("member", "selects.project-roles.member");
        projectRoles.put("viewer", "selects.project-roles.viewer");

        return JooqApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("pm_i18n")
                .iconSet(icon -> switch (icon) {
                    case SEARCH -> LucideIcon.SEARCH.create();
                    case BELL -> LucideIcon.BELL.create();
                    case THEME_DARK -> LucideIcon.MOON.create();
                    case THEME_LIGHT -> LucideIcon.SUN.create();
                    case BACK -> LucideIcon.ARROW_LEFT.create();
                    case PREVIOUS -> LucideIcon.CHEVRON_LEFT.create();
                    case NEXT -> LucideIcon.CHEVRON_RIGHT.create();
                    case ADD -> LucideIcon.PLUS.create();
                    case DELETE -> LucideIcon.TRASH_2.create();
                    case PREVIEW -> LucideIcon.EYE.create();
                    case PLAY -> LucideIcon.PLAY.create();
                    case DOWNLOAD -> LucideIcon.DOWNLOAD.create();
                    case EDIT -> LucideIcon.PENCIL.create();
                    case SAVE -> LucideIcon.CHECK.create();
                    case CANCEL -> LucideIcon.X.create();
                    case ACCESS_DENIED -> LucideIcon.BAN.create();
                    case HOME -> LucideIcon.HOUSE.create();
                })
                .identityAndAccessManagement(LocalIdentityAndAccessManagement.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .dataStoreConfig(usersConfig)
                        .roleResolutionStrategy(new ClassBasedRoleResolutionStrategy<>(
                                Map.of(
                                        PROJECT.getRecordType(), new JoinTableRoleResolutionStrategy<>(
                                                projectMemberStore,
                                                PROJECT_MEMBER.USER_ID,
                                                PROJECT_MEMBER.PROJECT_ID,
                                                PROJECT_MEMBER.ROLE,
                                                USERS.ID,
                                                PROJECT.ID
                                        )
                                ),
                                // Global role strategy
                                new JoinTableRoleResolutionStrategy<>(
                                        userRolesStore,
                                        rolesStore,
                                        USER_ROLES.USER_ID,
                                        USER_ROLES.ROLE_ID,
                                        ROLES.NAME,
                                        USERS.ID
                                )
                        ))
                        .availableRoles(com.github.appreciated.vortex_crud.core.config.model.Roles.builder().roles(List.of("admin", "manager", "developer", "viewer"))
                                .contextualRoles(List.of("owner")).build())
                        .defaultReadRoles(List.of("viewer"))
                        .defaultWriteRoles(List.of("admin", "manager"))
                        .signUpEnabled(true)
                        .loginView(DemoLoginView.class)
                        .signUpView(SignUpView.class)
                        .username(JooqFormElement.of(USERS.USERNAME, "route.users.labels.username").build())
                        .password(JooqFormElement.of(USERS.PASSWORD_HASH, "route.users.labels.password").build())
                        .signUpFields(List.of())
                        .build())
                .routes(routes)
                .selects(Selects.builder()
                        .configs(Map.of(
                                "project-status", projectStatuses,
                                "task-type", taskTypes,
                                "priority", priorities,
                                "sprint-status", sprintStatuses,
                                "project-roles", projectRoles,
                                "custom-field-entity-type", customFieldEntityTypes,
                                "custom-field-type", customFieldTypes,
                                "workflow-status", workflowStatuses,
                                "workflow-check", workflowChecks,
                                "workflow-action", workflowActions))
                        .build())
                .notificationPanelConfiguration(NotificationPanelConfiguration.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .dataStoreConfig(notificationConfig)
                        .userField(NOTIFICATION.USER_ID)
                        .timestampField(NOTIFICATION.CREATED_AT)
                        .messageField(NOTIFICATION.MESSAGE)
                        .messageParametersField(NOTIFICATION.MESSAGE_PARAMETERS)
                        .readStatusField(NOTIFICATION.IS_READ)
                        .readStatusValueForRead(1)
                        .readStatusValueForUnread(0)
                        .build())
                .build();
    }

    private void completeNewTask(TaskRecord task) {
        if (task.getProjectId() == null && task.getParentTaskId() != null) {
            task.setProjectId(dsl.select(TASK.PROJECT_ID).from(TASK).where(TASK.ID.eq(task.getParentTaskId())).fetchSingle().value1());
        }
        if (task.getProjectId() == null) {
            throw HookValidationException.forFieldKey(TASK.PROJECT_ID, "route.tasks.errors.project-required");
        }
        if (task.getTaskNumber() == null) {
            // Tasks created at the same time wait here, so that they don't get the same number
            dsl.select(PROJECT.ID).from(PROJECT).where(PROJECT.ID.eq(task.getProjectId())).forNoKeyUpdate().fetch();
            task.setTaskNumber(dsl.select(DSL.coalesce(DSL.max(TASK.TASK_NUMBER), 0).plus(1)).from(TASK)
                    .where(TASK.PROJECT_ID.eq(task.getProjectId())).fetchSingle().value1());
        }
        if (task.getReporterId() == null) task.setReporterId(currentUser.id());
        if (task.getStatus() == null) task.setStatus("todo");
    }

    private void requirePlanOfOwnProject(TaskRecord task) {
        if (task.getMilestoneId() != null && !dsl.fetchExists(MILESTONE, MILESTONE.ID.eq(task.getMilestoneId()).and(MILESTONE.PROJECT_ID.eq(task.getProjectId())))) {
            throw HookValidationException.forFieldKey(TASK.MILESTONE_ID, "route.tasks.errors.milestone-of-other-project");
        }
        if (task.getSprintId() != null && !dsl.fetchExists(SPRINT, SPRINT.ID.eq(task.getSprintId()).and(SPRINT.PROJECT_ID.eq(task.getProjectId())))) {
            throw HookValidationException.forFieldKey(TASK.SPRINT_ID, "route.tasks.errors.sprint-of-other-project");
        }
    }

    private void requireOwnComment(TaskCommentRecord comment) {
        if (!dsl.fetchExists(TASK_COMMENT, TASK_COMMENT.ID.eq(comment.getId()).and(TASK_COMMENT.AUTHOR_ID.eq(currentUser.<Integer>id())))) {
            throw HookValidationException.ofKey("route.tasks.errors.comment-of-other-user");
        }
    }

    /** Only members with this role can change a project. */
    private static void addOwnerAsMember(ProjectRecord project, JooqDataStore<ProjectMemberRecord> members) {
        if (project.getOwnerId() == null) return;
        var owner = members.newInstance();
        owner.setProjectId(project.getId());
        owner.setUserId(project.getOwnerId());
        owner.setRole("owner");
        owner.setJoinedAt(LocalDateTime.now());
        members.insertRecord(owner);
    }

    /**
     * Dynamic fields for one entity type: the field definitions live in the
     * {@code custom_field_definition} table, values are stored in the entity's
     * {@code custom_fields} JSON column.
     */
    private DynamicFieldsConfiguration<TableRecord<?>, TableField<?, ?>, TableImpl<?>> dynamicFields(
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> definitionsConfig,
            String entityType,
            TableField<?, String> storageField) {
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
