package com.github.appreciated.vortex_forge.example.jooq;

import com.github.appreciated.vortex_forge.core.config.model.NotificationPanelConfiguration;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqNotificationsRoute;
import static com.github.appreciated.vortex_forge.jooq.models.tables.Notification.NOTIFICATION;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.config.model.FieldValidator;
import io.github.dr0idbot.vlucide.LucideIcon;
import com.github.appreciated.vortex_forge.security.core.view.ApiKeysView;
import com.github.appreciated.vortex_forge.core.security.CurrentUser;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqApiResource;
import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextAreaField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.file_provider.LocalImageResourceProvider;
import com.github.appreciated.vortex_forge.core.file_provider.LocalPdfResourceProvider;
import com.github.appreciated.vortex_forge.core.file_provider.LocalVideoResourceProvider;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.GlobalRouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.ConnectDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormSlideFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.CommentsCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_forge.example.jooq.custom.SimpleMapDataStore;
import com.github.appreciated.vortex_forge.example.jooq.view.CustomView;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.*;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqManyToMany;
import com.github.appreciated.vortex_forge.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.*;
import com.github.appreciated.vortex_forge.security.core.strategy.JoinTableRoleResolutionStrategy;
import com.github.appreciated.vortex_forge.security.core.view.LocalIdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.security.core.view.SignUpView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.notification.Notification;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.github.appreciated.vortex_forge.example.jooq.ExampleRole.*;
import static com.github.appreciated.vortex_forge.core.config.model.ApplicationRole.roles;
import static com.github.appreciated.vortex_forge.example.jooq.Status.*;
import static com.github.appreciated.vortex_forge.jooq.models.tables.Documents.DOCUMENTS;
import static com.github.appreciated.vortex_forge.jooq.models.tables.Images.IMAGES;
import static com.github.appreciated.vortex_forge.jooq.models.tables.ChangeLog.CHANGE_LOG;
import static com.github.appreciated.vortex_forge.jooq.models.tables.ProjectTags.PROJECT_TAGS;
import static com.github.appreciated.vortex_forge.jooq.models.tables.Projects.PROJECTS;
import static com.github.appreciated.vortex_forge.jooq.models.tables.Roles.ROLES;
import static com.github.appreciated.vortex_forge.jooq.models.tables.TaskComments.TASK_COMMENTS;
import static com.github.appreciated.vortex_forge.jooq.models.tables.TaskHasTask.TASK_HAS_TASK;
import static com.github.appreciated.vortex_forge.jooq.models.tables.Tasks.TASKS;
import static com.github.appreciated.vortex_forge.jooq.models.tables.UserApiKey.USER_API_KEY;
import static com.github.appreciated.vortex_forge.jooq.models.tables.UserRoles.USER_ROLES;
import static com.github.appreciated.vortex_forge.jooq.models.tables.Users.USERS;
import static com.github.appreciated.vortex_forge.jooq.models.tables.Videos.VIDEOS;
import static io.github.dr0idbot.vlucide.LucideIcon.CALENDAR;
import static io.github.dr0idbot.vlucide.LucideIcon.CAMERA;
import static io.github.dr0idbot.vlucide.LucideIcon.CIRCLE_CHECK;
import static io.github.dr0idbot.vlucide.LucideIcon.CLIPBOARD_LIST;
import static io.github.dr0idbot.vlucide.LucideIcon.CODE;
import static io.github.dr0idbot.vlucide.LucideIcon.FACTORY;
import static io.github.dr0idbot.vlucide.LucideIcon.FILE;
import static io.github.dr0idbot.vlucide.LucideIcon.FILM;
import static io.github.dr0idbot.vlucide.LucideIcon.FILTER;
import static io.github.dr0idbot.vlucide.LucideIcon.LAYOUT_DASHBOARD;
import static io.github.dr0idbot.vlucide.LucideIcon.MENU;
import static io.github.dr0idbot.vlucide.LucideIcon.NOTEBOOK;
import static io.github.dr0idbot.vlucide.LucideIcon.SEARCH;
import static io.github.dr0idbot.vlucide.LucideIcon.TRASH_2;
import static io.github.dr0idbot.vlucide.LucideIcon.USER;

@Service
public class ExampleJooqConfiguration implements VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;
    private final CurrentUser currentUser;
    private final ReflectionService<TableField<?, ?>> reflectionService;

    public ExampleJooqConfiguration(DSLContext dsl, CurrentUser currentUser, ReflectionService<TableField<?, ?>> reflectionService) {
        this.reflectionService = reflectionService;
        this.dsl = dsl;
        this.currentUser = currentUser;
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        JooqDataStore<UsersRecord> usersStore = new JooqDataStore<>(USERS.getRecordType(), dsl);
        // Records every change of a project. Its form shows them
        AuditLog<TableRecord<?>, TableField<?, ?>, TableImpl<?>> auditLog = AuditLog.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(JooqDataStoreConfig.of(CHANGE_LOG)
                        .dataStoreInstance(new JooqDataStore<>(CHANGE_LOG.getRecordType(), dsl))
                        .fields(Map.of(CHANGE_LOG.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(CHANGE_LOG.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()))
                        .build())
                .tableField(CHANGE_LOG.TABLE_NAME)
                .recordField(CHANGE_LOG.RECORD_ID)
                .typeField(CHANGE_LOG.TYPE)
                .changesField(CHANGE_LOG.CHANGES)
                .timeField(CHANGE_LOG.CHANGED_AT)
                .userField(CHANGE_LOG.USER_ID)
                .user(currentUser::id)
                .apiKeyField(CHANGE_LOG.API_KEY)
                .apiKey(currentUser::apiKey)
                .reflectionService(reflectionService)
                .build();
        JooqDataStore<ProjectsRecord> projectsStore = new JooqDataStore<>(PROJECTS.getRecordType(), dsl,
                DataStoreHooks.<ProjectsRecord>builder().afterChange(auditLog.of("projects")).build()).withTrash(PROJECTS.DELETED_AT);
        JooqDataStore<TasksRecord> tasksStore = new JooqDataStore<>(TASKS.getRecordType(), dsl);
        JooqDataStore<TaskHasTaskRecord> taskHasTaskStore = new JooqDataStore<>(TASK_HAS_TASK.getRecordType(), dsl);
        JooqDataStore<TaskCommentsRecord> commentsStore = new JooqDataStore<>(TASK_COMMENTS.getRecordType(), dsl);
        JooqDataStore<ImagesRecord> imagesStore = new JooqDataStore<>(IMAGES.getRecordType(), dsl);
        JooqDataStore<VideosRecord> videosStore = new JooqDataStore<>(VIDEOS.getRecordType(), dsl);
        JooqDataStore<DocumentsRecord> documentsStore = new JooqDataStore<>(DOCUMENTS.getRecordType(), dsl);
        JooqDataStore<ProjectTagsRecord> projectTagsStore = new JooqDataStore<>(PROJECT_TAGS.getRecordType(), dsl);
        JooqDataStore<RolesRecord> rolesStore = new JooqDataStore<>(ROLES.getRecordType(), dsl);
        JooqDataStore<UserRolesRecord> userRolesStore = new JooqDataStore<>(USER_ROLES.getRecordType(), dsl);

        // Custom DataStore
        SimpleMapDataStore notesStore = new SimpleMapDataStore();

        var projectsConfig = JooqDataStoreConfig.of(PROJECTS)
                .dataStoreInstance(projectsStore)
                .fields(Map.of(
                        PROJECTS.ID, JooqNumericIdField.builder().build(),
                        PROJECTS.NAME, JooqTextField.builder().required(true).validators(List.of(FieldValidator.maxLength(255))).build(),
                        PROJECTS.DESCRIPTION, JooqMarkDownField.builder().validators(List.of(FieldValidator.maxLength(500))).build(),
                        PROJECTS.BUDGET, JooqBigDecimalField.builder().build(),
                        PROJECTS.TAGS_MULTI, JooqMultiSelectValueField.builder().values("project-tags").build(),
                        PROJECTS.ACTIVE, JooqSwitchField.builder().build(),
                        PROJECTS.START_DATE, JooqDateField.builder().build(),
                        PROJECTS.END_DATE, JooqDateField.builder().build(),
                        PROJECTS.CREATED_AT, JooqDateTimePickerField.builder().moment(true).build(),
                        PROJECTS.UPDATED_AT, JooqDateTimePickerField.builder().moment(true).build()))
                .build();

        var userApiKeyConfig = JooqDataStoreConfig.of(USER_API_KEY)
                .dataStoreInstance(new JooqDataStore<>(USER_API_KEY.getRecordType(), dsl))
                .fields(Map.of(
                        USER_API_KEY.ID, JooqNumericIdField.builder().build(),
                        USER_API_KEY.TITLE, JooqTextField.builder().required(true).build()))
                .build();
        var usersConfig = JooqDataStoreConfig.of(USERS)
                .dataStoreInstance(usersStore)
                .fields(Map.of(
                        USERS.ID, JooqNumericIdField.builder().build(),
                        USERS.USERNAME, JooqEmailField.builder().build(),
                        USERS.PASSWORD_HASH, JooqPasswordField.builder().required(true).validators(List.of(FieldValidator.maxLength(72))).build(),
                        USERS.FIRST_NAME, JooqTextField.builder().build(),
                        USERS.LAST_NAME, JooqTextField.builder().build(),
                        USERS.CREATED_AT, JooqDateTimePickerField.builder().moment(true).build(),
                        USERS.DISABLED, JooqCheckboxField.builder().build()
                ))
                .build();

        var tasksConfig = JooqDataStoreConfig.of(TASKS)
                .dataStoreInstance(tasksStore)
                .fields(Map.of(
                        TASKS.ID, JooqNumericIdField.builder().build(),
                        TASKS.TITLE, JooqTextField.builder().required(true).validators(List.of(FieldValidator.maxLength(255))).build(),
                        TASKS.DESCRIPTION, JooqTextAreaField.builder().required(false).validators(List.of(FieldValidator.maxLength(255))).build(),
                        TASKS.ASSIGNED_TO, JooqReferenceField.builder().dataStore(usersStore).field(TASKS.ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        TASKS.STATUS, JooqSelectField.builder().values("task-status").build(),
                        TASKS.DUE_DATE, JooqDateField.builder().build(),
                        TASKS.ROW_INDEX, JooqIntegerField.builder().build(),
                        TASKS.CREATED_AT, JooqDateTimePickerField.builder().moment(true).build(),
                        TASKS.UPDATED_AT, JooqDateTimePickerField.builder().moment(true).build()))
                .build();

        var taskHasTaskConfig = JooqDataStoreConfig.of(TASK_HAS_TASK)
                .dataStoreInstance(taskHasTaskStore)
                .fields(Map.of(
                        TASK_HAS_TASK.TASK_ID, JooqNumericIdField.builder().build(),
                        TASK_HAS_TASK.RELATED_TASK_ID, JooqNumericIdField.builder().build()))
                .build();

        var commentsConfig = JooqDataStoreConfig.of(TASK_COMMENTS)
                .dataStoreInstance(commentsStore)
                .fields(Map.of(
                        TASK_COMMENTS.ID, JooqNumericIdField.builder().build(),
                        TASK_COMMENTS.COMMENT_TEXT, JooqTextAreaField.builder().required(false).validators(List.of(FieldValidator.maxLength(1000))).build(),
                        TASK_COMMENTS.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(TASK_COMMENTS.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        TASK_COMMENTS.CREATED_AT, JooqDateTimePickerField.builder().moment(true).build()))
                .build();

        var imagesConfig = JooqDataStoreConfig.of(IMAGES)
                .dataStoreInstance(imagesStore)
                .fields(Map.of(
                        IMAGES.ID, JooqNumericIdField.builder().build(),
                        IMAGES.TITLE, JooqTextField.builder().required(true).validators(List.of(FieldValidator.maxLength(255))).build(),
                        IMAGES.URL, JooqImageField.builder().resourceProvider(new LocalImageResourceProvider()).build()
                ))
                .build();

        var videosConfig = JooqDataStoreConfig.typed(VIDEOS)
                .dataStoreInstance(videosStore)
                .field(VIDEOS.ID, JooqNumericIdField.builder().build())
                .field(VIDEOS.TITLE, JooqTextField.builder().required(true).validators(List.of(FieldValidator.maxLength(255))).build())
                .field(VIDEOS.URL, JooqVideoField.builder().resourceProvider(new LocalVideoResourceProvider()).build())
                .build();

        var documentsConfig = JooqDataStoreConfig.of(DOCUMENTS)
                .dataStoreInstance(documentsStore)
                .fields(Map.of(
                        DOCUMENTS.ID, JooqNumericIdField.builder().build(),
                        DOCUMENTS.TITLE, JooqTextField.builder().required(true).build(),
                        DOCUMENTS.PDF, JooqPdfField.builder().resourceProvider(new LocalPdfResourceProvider()).build()
                ))
                .build();

        var projectTagsConfig = JooqDataStoreConfig.of(PROJECT_TAGS)
                .dataStoreInstance(projectTagsStore)
                .fields(Map.of(
                        PROJECT_TAGS.ID, JooqNumericIdField.builder().build(),
                        PROJECT_TAGS.PROJECT_ID, JooqIntegerField.builder().build(),
                        PROJECT_TAGS.TAG, JooqTextField.builder().build()
                )).build();

        // Custom in-memory data store configuration
        // Using DataStoreConfig with String field names (same pattern as JPA!)
        var notesConfig = DataStoreConfig.<SimpleMapDataStore.Note, String, SimpleMapDataStore>builder()
                .factory(notesStore)  // Use the datastore instance itself as the key!
                .dataStoreInstance(notesStore)
                .fields(Map.of(
                        "title", TextField.<SimpleMapDataStore.Note, String, SimpleMapDataStore>builder().build(),
                        "content", TextAreaField.<SimpleMapDataStore.Note, String, SimpleMapDataStore>builder().build()
                ))
                .build();

        var taskForm = JooqFormRoute.builder()
                .titleField(TASKS.TITLE)
                .fields(List.of(
                        JooqFormSection.of("route.tasks.sections.details", List.of(
                                JooqFormElement.of(TASKS.TITLE, "route.tasks.labels.title").build(),
                                JooqFormElement.of(TASKS.DESCRIPTION, "route.tasks.labels.description").build()
                        )).build(),
                        JooqFormSection.of("route.tasks.sections.planning", List.of(
                                JooqFormElement.of(TASKS.STATUS, "route.tasks.labels.status").build(),
                                JooqFormElement.of(TASKS.DUE_DATE, "route.tasks.labels.due_date").build(),
                                JooqFormElement.of(TASKS.ASSIGNED_TO, "route.tasks.labels.assigned_to")
                                        // Without a password, the new user can't sign in yet
                                        .createForm(usersConfig, JooqFormRoute.builder()
                                                .titleField(USERS.USERNAME)
                                                .fields(List.of(
                                                        JooqFormElement.of(USERS.USERNAME, "route.profile.labels.username").build(),
                                                        JooqFormElement.of(USERS.FIRST_NAME, "route.profile.labels.first_name").build(),
                                                        JooqFormElement.of(USERS.LAST_NAME, "route.profile.labels.last_name").build()))
                                                .build())
                                        .build()
                        )).build(),
                        JooqCollection.builder()
                                .label("route.tasks.labels.comments")
                                .field(TASK_COMMENTS.COMMENT_TEXT)
                                .listFactory(new CommentsCollectionFactory<>(TASK_COMMENTS.COMMENT_TEXT, TASK_COMMENTS.USER_ID, TASK_COMMENTS.CREATED_AT))
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(commentsConfig)
                                .oneToMany(new JooqOneToMany(TASK_COMMENTS.TASK_ID))
                                .children(List.of(TASK_COMMENTS.COMMENT_TEXT))
                                .emptyMessage("route.tasks.labels.comments-empty-message")
                                .form(JooqFormRoute.builder()
                                        .titleField(TASK_COMMENTS.COMMENT_TEXT)
                                        .fields(List.of(
                                                JooqFormElement.of(TASK_COMMENTS.COMMENT_TEXT, "route.tasks.labels.comment").build()
                                        ))
                                        .build()
                                ).build(),
                        JooqCollection.builder()
                                .label("route.tasks.labels.related-tasks")
                                .field(TASKS.TITLE)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new ConnectDialogFactory<>())
                                .dataStoreConfig(tasksConfig)
                                .manyToMany(new JooqManyToMany(
                                        TASK_HAS_TASK.TASK_ID,
                                        TASK_HAS_TASK.RELATED_TASK_ID,
                                        TASKS.ID,
                                        TASK_HAS_TASK))
                                .children(List.of(TASKS.TITLE))
                                .emptyMessage("route.tasks.labels.related-tasks-empty-message")
                                .titleField(TASKS.TITLE)
                                .build())
                )
                .build();

        var projectForm = JooqFormRoute.builder()
                .titleField(PROJECTS.NAME)
                .helpText("route.projects.help")
                .formValidators(List.of(
                        FormValidator.afterOrEqual(PROJECTS.END_DATE, PROJECTS.START_DATE, "route.projects.errors.end-before-start")
                ))
                .fields(List.of(
                        JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").build(),
                        JooqFormElement.of(PROJECTS.TAGS_MULTI, "route.projects.labels.tags_multi").build(),
                        JooqFormElement.of(PROJECTS.DESCRIPTION, "route.projects.labels.description").span(2).build(),
                        JooqCollection.builder()
                                .span(2)
                                .label("route.projects.labels.tags_collection")
                                .field(PROJECT_TAGS.TAG)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(projectTagsConfig)
                                .oneToMany(new JooqOneToMany(PROJECT_TAGS.PROJECT_ID))
                                .children(List.of(PROJECT_TAGS.TAG))
                                .emptyMessage("route.projects.labels.no_tags")
                                .form(JooqFormRoute.builder()
                                        .titleField(PROJECT_TAGS.TAG)
                                        .fields(List.of(JooqFormElement.of(PROJECT_TAGS.TAG, "route.projects.labels.tag").build()))
                                        .build())
                                .build()
                ))
                .contextFields(List.of(
                        JooqFormElement.of(PROJECTS.ACTIVE, "route.projects.labels.active").build(),
                        JooqFormElement.of(PROJECTS.BUDGET, "route.projects.labels.budget").helperText("route.projects.labels.budget.helper").build(),
                        JooqFormElement.of(PROJECTS.START_DATE, "route.projects.labels.start_date").build(),
                        JooqFormElement.of(PROJECTS.END_DATE, "route.projects.labels.end_date").build()
                ))
                .build();

        var imageForm = JooqFormRoute.builder()
                .titleField(IMAGES.TITLE)
                .fields(List.of(
                        JooqFormElement.of(IMAGES.TITLE, "route.images.labels.title").build(),
                        JooqFormElement.of(IMAGES.URL, "route.images.labels.image").build()
                ))
                .build();

        var documentForm = JooqFormRoute.builder()
                .titleField(DOCUMENTS.TITLE)
                .fields(List.of(
                        JooqFormElement.of(DOCUMENTS.TITLE, "Title").build(),
                        JooqFormElement.of(DOCUMENTS.PDF, "PDF").build()
                ))
                .build();

        var imageSlideForm = JooqFormRoute.builder()
                .dialogFactory(FormSlideFactory.docked())
                .titleField(IMAGES.TITLE)
                .fields(List.of(
                                JooqFormElement.of(IMAGES.TITLE, "route.images.labels.title").build(),
                                JooqFormElement.of(IMAGES.URL, "route.images.labels.image").build()
                        )
                )
                .build();

        var videoForm = JooqFormRoute.forTable(VIDEOS)
                .titleField(VIDEOS.TITLE)
                .field(VIDEOS.TITLE, "route.videos.labels.title")
                .field(VIDEOS.URL, "route.videos.labels.video")
                .build();

        // Routes map can accept any RouteRenderer type (jOOQ, JPA, or custom)
        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("overview", JooqPageRoute.builder()
                .title("route.overview.title")
                .iconFactory(LAYOUT_DASHBOARD::create)
                .section((context, query) -> new Div(new Anchor("projects-list",
                        UI.getCurrent().getTranslation("route.overview.projects", projectsConfig.dataStoreInstance().count()))))
                .section((context, query) -> new Div(new Anchor("open-tasks",
                        UI.getCurrent().getTranslation("route.overview.tasks", tasksConfig.dataStoreInstance().count()))))
                .build());
        routes.put("api-keys", JooqPageRoute.builder()
                .title("api-keys.title")
                .iconFactory(LucideIcon.KEY::create)
                .section((context, query) -> new ApiKeysView<>(context))
                .build());
        routes.put("search", JooqSearchRoute.builder()
                .title("route.search.title")
                .iconFactory(SEARCH::create)
                .build());
        routes.put("projects-cards", JooqGridRoute.builder()
                .defaultRoute(true)
                .dataStoreConfig(projectsConfig)
                .iconFactory(FACTORY::create)
                .title("route.projects.title-cards")
                .titleField(PROJECTS.NAME)
                .descriptionField(PROJECTS.DESCRIPTION)
                .writeRoles(roles(ADMIN, MANAGER))
                .actions(List.of(
                        GlobalRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                                .componentFactory(() -> new Button("Global Action"))
                                .handler((context) -> Notification.show("Global Action Clicked"))
                                .build()
                ))
                .form(projectForm)
                .build());
        var projectsList = JooqListRoute.builder()
                .dataStoreConfig(projectsConfig)
                .iconFactory(FACTORY::create)
                .title("route.projects.title-list")
                .searchField(PROJECTS.NAME)
                .columns(List.of(
                        JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").avatar(true).build(),
                        JooqFormElement.of(PROJECTS.DESCRIPTION, "route.projects.labels.description").build(),
                        JooqFormElement.of(PROJECTS.START_DATE, "route.projects.labels.start_date").build(),
                        JooqFormElement.of(PROJECTS.END_DATE, "route.projects.labels.end_date").build()
                ))
                .writeRoles(roles(ADMIN, MANAGER, EDITOR))
                .inlineEditable(true)
                .exportEnabled(true)
                .importEnabled(true)
                .showCountBadge(true)
                .form(projectForm)
                .build()
                .filterableColumns(List.of(PROJECTS.NAME, PROJECTS.DESCRIPTION, PROJECTS.START_DATE, PROJECTS.END_DATE));
        routes.put("projects-list", projectsList);
        routes.put("projects-trash", JooqListRoute.builder()
                .dataStoreConfig(projectsConfig.trash())
                .iconFactory(TRASH_2::create)
                .title("route.projects.title-trash")
                .searchField(PROJECTS.NAME)
                .columns(List.of(
                        JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").build(),
                        JooqFormElement.of(PROJECTS.START_DATE, "route.projects.labels.start_date").build()))
                .writeRoles(roles(ADMIN, MANAGER))
                .build());
        // Opened with the bell
        routes.put("notifications", JooqNotificationsRoute.builder().iconFactory(LucideIcon.BELL::create).build());
        routes.put("settings", JooqSettingsRoute.builder()
                .dataStoreConfig(projectsConfig)
                .title("route.settings.title")
                .subtitle("route.settings.subtitle")
                .iconFactory(LucideIcon.SETTINGS::create)
                .writeRoles(roles(ADMIN, MANAGER))
                .sections(List.of(
                        SettingsRoute.SettingsSection.<TableField<?, ?>>builder()
                                .title("route.settings.section.general")
                                .items(List.of(
                                        SettingsRoute.SettingsItem.<TableField<?, ?>>builder()
                                                .title("route.projects.labels.name")
                                                .summary("route.settings.project-name.summary")
                                                .field(PROJECTS.NAME)
                                                .build(),
                                        SettingsRoute.SettingsItem.<TableField<?, ?>>builder()
                                                .title("route.projects.labels.active")
                                                .summary("route.settings.project-active.summary")
                                                .field(PROJECTS.ACTIVE)
                                                .build()
                                ))
                                .build()
                ))
                .build());
        routes.put("tasks-list", JooqListRoute.builder()
                .title("route.tasks.title-list")
                .dataStoreConfig(tasksConfig)
                .iconFactory(LucideIcon.LIST_FILTER::create)
                .columns(List.of(
                        JooqFormElement.of(TASKS.TITLE, "route.tasks.labels.title").build(),
                        JooqFormElement.of(TASKS.STATUS, "route.tasks.labels.status").build(),
                        JooqFormElement.of(TASKS.ASSIGNED_TO, "route.tasks.labels.assigned_to").build(),
                        JooqFormElement.of(TASKS.DUE_DATE, "route.tasks.labels.due_date").build()
                ))
                .filterBuilderEnabled(true)
                .form(taskForm)
                .build());
        routes.put("open-tasks", JooqKanbanRoute.builder()
                .iconFactory(CLIPBOARD_LIST::create)
                .dataStoreConfig(tasksConfig)
                .title("route.open-tasks.title")
                .titleField(TASKS.TITLE)
                .descriptionField(TASKS.DESCRIPTION)
                .columnField(TASKS.STATUS)
                .details(List.of(
                        JooqFormElement.of(TASKS.DUE_DATE, "route.tasks.labels.due_date").build(),
                        JooqFormElement.of(TASKS.ASSIGNED_TO, "route.tasks.labels.assigned_to").build()))
                .rowIndexField(TASKS.ROW_INDEX)
                .searchField(TASKS.TITLE)
                .writeRoles(roles(ADMIN, MANAGER, EDITOR, VIEWER))
                .form(taskForm)
                .build());
        routes.put("done-tasks", JooqMasterDetailRoute.builder()
                .iconFactory(CIRCLE_CHECK::create)
                .dataStoreConfig(tasksConfig)
                .title("route.done-tasks.title")
                .titleField(TASKS.TITLE)
                .descriptionField(TASKS.DESCRIPTION)
                .writeRoles(roles(ADMIN, MANAGER))
                .form(taskForm)
                .build());
        var imagesGrid = JooqGridRoute.builder()
                .dataStoreConfig(imagesConfig)
                .iconFactory(CAMERA::create)
                .title("route.images-cards")
                .titleField(IMAGES.TITLE)
                .imageField(IMAGES.URL)
                .resourceProvider(new LocalImageResourceProvider())
                .writeRoles(roles(ADMIN))
                .form(imageForm)
                .build();
        routes.put("images-grid", imagesGrid);
        routes.put("images-list", JooqListRoute.builder()
                .dataStoreConfig(imagesConfig)
                .iconFactory(CAMERA::create)
                .title("route.images-list")
                .searchField(IMAGES.TITLE)
                .columns(List.of(
                        JooqFormElement.of(IMAGES.URL, "route.images.labels.image").build(),
                        JooqFormElement.of(IMAGES.TITLE, "route.images.labels.title").build()
                ))
                .writeRoles(roles(ADMIN))
                .form(imageForm)
                .build());

        routes.put("images-slide", JooqGridRoute.builder()
                .dataStoreConfig(imagesConfig)
                .iconFactory(CAMERA::create)
                .title("route.images-cards")
                .titleField(IMAGES.TITLE)
                .imageField(IMAGES.URL)
                .resourceProvider(new LocalImageResourceProvider())
                .writeRoles(roles(ADMIN))
                .form(imageSlideForm)
                .build());

        routes.put("videos-grid", JooqGridRoute.forTable(VIDEOS)
                .dataStoreConfig(videosConfig)
                .iconFactory(FILM::create)
                .title("route.videos.title-cards")
                .titleField(VIDEOS.TITLE)
                .writeRoles(roles(ADMIN))
                .form(videoForm)
                .build());

        routes.put("videos-list", JooqListRoute.forTable(VIDEOS)
                .dataStoreConfig(videosConfig)
                .iconFactory(FILM::create)
                .title("route.videos.title-list")
                .searchField(VIDEOS.TITLE)
                .column(VIDEOS.TITLE, "route.videos.labels.title")
                .column(VIDEOS.URL, "route.videos.labels.video")
                .writeRoles(roles(ADMIN))
                .form(videoForm)
                .build());

        routes.put("submenu", JooqSubmenuRoute.builder()
                .iconFactory(MENU::create)
                .dataStoreConfig(projectsConfig)
                .title("route.submenu.title")
                .routes(Map.of(
                        "projects", projectsList,
                        "images", imagesGrid))
                .build());

        routes.put("profile", JooqSingleFormRoute.builder()
                .iconFactory(USER::create)
                .dataStoreConfig(usersConfig)
                .title("route.profile.title")
                .entityFilterField(USERS.ID)
                .entityFilterValueProvider(currentUser::id)
                .titleField(USERS.USERNAME)
                .fields(List.of(
                        JooqFormElement.of(USERS.USERNAME, "route.profile.labels.username").build(),
                        JooqFormElement.of(USERS.FIRST_NAME, "route.profile.labels.first_name").build(),
                        JooqFormElement.of(USERS.LAST_NAME, "route.profile.labels.last_name").build(),
                        JooqFormElement.of(USERS.CREATED_AT, "route.profile.labels.created_at").build()
                ))
                .build());

        routes.put("calendar", JooqCalendarRoute.builder()
                .title("route.calendar.title")
                .iconFactory(CALENDAR::create)
                .dataStoreConfig(projectsConfig)
                .titleField(PROJECTS.NAME)
                .searchField(PROJECTS.NAME)
                .startDateField(PROJECTS.START_DATE)
                .endDateField(PROJECTS.END_DATE)
                .descriptionField(PROJECTS.DESCRIPTION)
                // The projects of the sample data are from this year
                .initialDate(() -> LocalDate.of(2023, 1, 1))
                .build());

        // Custom in-memory data store route
        // Uses String field names (simple and framework-agnostic!)
        routes.put("notes", GridRoute.<SimpleMapDataStore.Note, String, SimpleMapDataStore>builder()
                .dataStoreConfig(notesConfig)
                .iconFactory(NOTEBOOK::create)
                .title("route.notes.title")
                .titleField("title")
                .descriptionField("content")
                .form(FormRoute.<SimpleMapDataStore.Note, String, SimpleMapDataStore>builder()
                        .titleField("title")
                        .fields(List.of(
                                FormElement.<SimpleMapDataStore.Note, String, SimpleMapDataStore>builder()
                                        .field("title")
                                        .label("route.notes.labels.title")
                                        .build(),
                                FormElement.<SimpleMapDataStore.Note, String, SimpleMapDataStore>builder()
                                        .field("content")
                                        .label("route.notes.labels.content")
                                        .build()
                        ))
                        .build())
                .build());

        routes.put("custom", JooqCustomRoute.builder()
                .title("route.custom.title")
                .iconFactory(CODE::create)
                .componentClass(CustomView.class)
                .build());

        routes.put("documents", JooqGridRoute.builder()
                .dataStoreConfig(documentsConfig)
                .iconFactory(FILE::create)
                .title("route.documents.title")
                .titleField(DOCUMENTS.TITLE)
                .form(documentForm)
                .build());

        routes.put("filtered-grid", JooqGridRoute.builder()
                .dataStoreConfig(imagesConfig)
                .iconFactory(FILTER::create)
                .title("route.filtered-grid.title")
                .titleField(IMAGES.TITLE)
                .imageField(IMAGES.URL)
                .resourceProvider(new LocalImageResourceProvider())
                .filter(StaticRouteFilter.<TableField<?, ?>>builder()
                        .field(IMAGES.TITLE)
                        .filterValue("Red")
                        .build())
                .writeRoles(roles(ADMIN))
                .form(imageForm)
                .build());

        LinkedHashMap<Status, String> taskStatuses = new LinkedHashMap<>();
        taskStatuses.put(TODO, "selects.task-status.todo");
        taskStatuses.put(OPEN, "selects.task-status.open");
        taskStatuses.put(WORK_IN_PROGRESS, "selects.task-status.progress");
        taskStatuses.put(CLOSED, "selects.task-status.closed");

        LinkedHashMap<String, String> projectTags = new LinkedHashMap<>();
        projectTags.put("tag1", "selects.project-tags.tag1");
        projectTags.put("tag2", "selects.project-tags.tag2");
        projectTags.put("tag3", "selects.project-tags.tag3");


        return JooqApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("some_i18n")
                .notificationPanelConfiguration(NotificationPanelConfiguration.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .dataStoreConfig(JooqDataStoreConfig.of(NOTIFICATION)
                                .dataStoreInstance(new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl))
                                .fields(Map.of(NOTIFICATION.ID, JooqNumericIdField.builder().build()))
                                .build())
                        .userField(NOTIFICATION.USER_ID)
                        .messageField(NOTIFICATION.MESSAGE)
                        .messageParametersField(NOTIFICATION.MESSAGE_PARAMETERS)
                        .timestampField(NOTIFICATION.CREATED_AT)
                        .readStatusField(NOTIFICATION.IS_READ)
                        .linkField(NOTIFICATION.LINK)
                        .build())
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
                .identityAndAccessManagement(
                        LocalIdentityAndAccessManagement.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                                .dataStoreConfig(usersConfig)
                                .roleResolutionStrategy(new JoinTableRoleResolutionStrategy<>(
                                        userRolesStore,
                                        rolesStore,
                                        USER_ROLES.USER_ID,
                                        USER_ROLES.ROLE_ID,
                                        ROLES.NAME,
                                        USERS.ID
                                ))
                                .availableRoles(Roles.builder().roles(roles(ADMIN, MANAGER, EDITOR, VIEWER, GUEST)).build())
                                .defaultReadRoles(roles(ADMIN, MANAGER, EDITOR, VIEWER))
                                .defaultWriteRoles(roles(ADMIN))
                                .signUpEnabled(true)
                                .signUpRole(VIEWER.roleName())
                                .disabledField(USERS.DISABLED)
                                .apiKeys(new ApiKeys<>(userApiKeyConfig, USER_API_KEY.USER_ID, USER_API_KEY.KEY_HASH, USER_API_KEY.TITLE, USER_API_KEY.CREATED_AT))
                                .loginView(DemoLoginView.class)
                                .signUpView(SignUpView.class)
                                .username(JooqFormElement.of(USERS.USERNAME, "route.profile.labels.username").build())
                                .password(JooqFormElement.of(USERS.PASSWORD_HASH, "route.profile.labels.password").build())
                                .signUpFields(List.of(
                                        JooqFormElement.of(USERS.FIRST_NAME, "route.profile.labels.first_name").build(),
                                        JooqFormElement.of(USERS.LAST_NAME, "route.profile.labels.last_name").build()
                                ))
                                .build()
                )
                .routes(routes)
                .apiVersions(ApiVersions.startingWith("2026-12-01")
                        .version("2026-12-28", changes -> changes.renameField("tasks", "assignee", "assignedTo")))
                .apiResources(Map.of(
                        "projects", JooqApiResource.builder()
                                .dataStoreConfig(projectsConfig)
                                .fields(List.of(
                                        ApiResourceField.of(PROJECTS.NAME, "name"),
                                        ApiResourceField.of(PROJECTS.DESCRIPTION, "description"),
                                        ApiResourceField.of(PROJECTS.BUDGET, "budget"),
                                        ApiResourceField.of(PROJECTS.TAGS_MULTI, "tags"),
                                        ApiResourceField.of(PROJECTS.ACTIVE, "active"),
                                        ApiResourceField.of(PROJECTS.START_DATE, "startDate"),
                                        ApiResourceField.of(PROJECTS.END_DATE, "endDate")))
                                .operations(Set.of(ApiOperation.CREATE, ApiOperation.UPDATE, ApiOperation.DELETE))
                                .writeRoles(roles(ADMIN, MANAGER))
                                .build(),
                        "tasks", JooqApiResource.builder()
                                .dataStoreConfig(tasksConfig)
                                .fields(List.of(
                                        ApiResourceField.of(TASKS.TITLE),
                                        ApiResourceField.of(TASKS.STATUS),
                                        ApiResourceField.of(TASKS.ASSIGNED_TO, "assignedTo"),
                                        ApiResourceField.of(TASKS.DUE_DATE, "dueDate"),
                                        ApiResourceField.readOnly(TASKS.UPDATED_AT, "updatedAt")))
                                .build()))
                .selects(Selects.builder()
                        .configs(Map.of("task-status", taskStatuses, "project-tags", projectTags))
                        .build())
                .build();
    }
}
