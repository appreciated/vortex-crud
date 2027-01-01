package com.github.appreciated.vortex_forge.example.jpa;

import com.github.appreciated.vortex_forge.example.jpa.repository.UserNotificationRepository;
import com.github.appreciated.vortex_forge.core.config.model.NotificationPanelConfiguration;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaNotificationsRoute;
import io.github.dr0idbot.vlucide.LucideIcon;
import com.github.appreciated.vortex_forge.example.jpa.entity.Project;
import com.github.appreciated.vortex_forge.example.jpa.entity.User;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.security.core.view.ApiKeysView;
import com.github.appreciated.vortex_forge.core.security.CurrentUser;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaApiResource;
import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextAreaField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.file_provider.LocalImageResourceProvider;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.GlobalRouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.ConnectDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormSlideFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.CommentsCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_forge.example.jpa.custom.SimpleMapDataStore;
import com.github.appreciated.vortex_forge.example.jpa.entity.Status;
import com.github.appreciated.vortex_forge.example.jpa.entity.Video;
import com.github.appreciated.vortex_forge.example.jpa.repository.*;
import com.github.appreciated.vortex_forge.example.jpa.view.CustomView;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_forge.jpa.service.JpaManyToMany;
import com.github.appreciated.vortex_forge.jpa.service.JpaOneToMany;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_forge.jpa.service.datastore.JpaFieldService;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.*;
import com.github.appreciated.vortex_forge.security.core.strategy.FieldBasedRoleResolutionStrategy;
import com.github.appreciated.vortex_forge.security.core.view.LocalIdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.security.core.view.SignUpView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.notification.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.github.appreciated.vortex_forge.example.jpa.ExampleRole.*;
import static com.github.appreciated.vortex_forge.core.config.model.ApplicationRole.roles;
import static com.github.appreciated.vortex_forge.example.jpa.entity.Status.*;
import static io.github.dr0idbot.vlucide.LucideIcon.CALENDAR;
import static io.github.dr0idbot.vlucide.LucideIcon.CAMERA;
import static io.github.dr0idbot.vlucide.LucideIcon.CIRCLE_CHECK;
import static io.github.dr0idbot.vlucide.LucideIcon.CLIPBOARD_LIST;
import static io.github.dr0idbot.vlucide.LucideIcon.CODE;
import static io.github.dr0idbot.vlucide.LucideIcon.FACTORY;
import static io.github.dr0idbot.vlucide.LucideIcon.FILE;
import static io.github.dr0idbot.vlucide.LucideIcon.FILM;
import static io.github.dr0idbot.vlucide.LucideIcon.LAYOUT_DASHBOARD;
import static io.github.dr0idbot.vlucide.LucideIcon.MENU;
import static io.github.dr0idbot.vlucide.LucideIcon.NOTEBOOK;
import static io.github.dr0idbot.vlucide.LucideIcon.SEARCH;
import static io.github.dr0idbot.vlucide.LucideIcon.USER;

@Service
public class ExampleJpaConfiguration implements VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final ImageRepository imageRepository;
    private final ProjectRepository projectRepository;
    private final ChangeLogRepository changeLogRepository;
    private final UserNotificationRepository notificationRepository;
    private final ReflectionService<String> reflectionService;
    private final ProjectTagRepository projectTagRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final TaskRepository taskRepository;
    private final RoleRepository roleRepository;
    private final UserApiKeyRepository userApiKeyRepository;
    private final UserRepository userRepository;
    private final VideoRepository videoRepository;
    private final DocumentRepository documentRepository;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;
    private final JpaFieldService fieldService;
    private final CurrentUser currentUser;

    // Marker key for custom data store - cast required due to type erasure
    @SuppressWarnings("unchecked")
    private static final JpaRepository<?, ?> NOTES_KEY = (JpaRepository<?, ?>) java.lang.reflect.Proxy.newProxyInstance(
            ExampleJpaConfiguration.class.getClassLoader(),
            new Class[]{JpaRepository.class},
            (proxy, method, args) -> {
                if (method.getName().equals("toString")) return "NotesDataStore";
                if (method.getName().equals("hashCode")) return 42;
                if (method.getName().equals("equals")) return proxy == args[0];
                return null;
            }
    );

    public ExampleJpaConfiguration(
            ImageRepository imageRepository,
            ProjectRepository projectRepository,
            ProjectTagRepository projectTagRepository,
            TaskCommentRepository taskCommentRepository,
            TaskRepository taskRepository,
            RoleRepository roleRepository,
            UserApiKeyRepository userApiKeyRepository,
            UserRepository userRepository,
            VideoRepository videoRepository,
            DocumentRepository documentRepository,
            JpaFieldAnnotationRegistryService annotationRegistryService,
            JpaFieldService fieldService,
            CurrentUser currentUser,
            ChangeLogRepository changeLogRepository,
            UserNotificationRepository notificationRepository,
            ReflectionService<String> reflectionService
    ) {
        this.changeLogRepository = changeLogRepository;
        this.notificationRepository = notificationRepository;
        this.reflectionService = reflectionService;
        this.currentUser = currentUser;
        this.imageRepository = imageRepository;
        this.projectRepository = projectRepository;
        this.projectTagRepository = projectTagRepository;
        this.taskCommentRepository = taskCommentRepository;
        this.taskRepository = taskRepository;
        this.roleRepository = roleRepository;
        this.userApiKeyRepository = userApiKeyRepository;
        this.userRepository = userRepository;
        this.videoRepository = videoRepository;
        this.documentRepository = documentRepository;
        this.annotationRegistryService = annotationRegistryService;
        this.fieldService = fieldService;
    }

    private <T> JpaRepositoryDataStore<T> createStore(JpaRepository<T, ?> repo) {
        return new JpaRepositoryDataStore<>(repo, annotationRegistryService);
    }

    @Override
    public com.github.appreciated.vortex_forge.core.config.model.Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        // 1. Create DataStores
        var userStore = createStore(userRepository);
        // Records every change of a project. Its form shows them
        var auditLog = AuditLog.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder()
                .dataStoreConfig(JpaDataStoreConfig.builder(changeLogRepository, createStore(changeLogRepository))
                        .withServices(fieldService, Map.of(User.class, userStore)).build())
                .tableField("tableName")
                .recordField("recordId")
                .typeField("type")
                .changesField("changes")
                .timeField("changedAt")
                .userField("user")
                .user(() -> currentUser.id() == null ? null : userRepository.getReferenceById(currentUser.id()))
                .apiKeyField("apiKey")
                .apiKey(currentUser::apiKey)
                .reflectionService(reflectionService)
                .build();
        var projectStore = new JpaRepositoryDataStore<>(projectRepository, annotationRegistryService,
                DataStoreHooks.<Project>builder().afterChange(auditLog.of("projects")).build()).withTrash("deletedAt");
        var projectTagStore = createStore(projectTagRepository);
        var taskStore = createStore(taskRepository);
        var commentStore = createStore(taskCommentRepository);
        var imageStore = createStore(imageRepository);
        var videoStore = createStore(videoRepository);
        var documentStore = createStore(documentRepository);
        VortexDataStore<String, SimpleMapDataStore.Note> notesStore = new SimpleMapDataStore();

        // 2. Build map of Class -> DataStore
        Map<Class<?>, VortexDataStore> storeMap = new HashMap<>();
        storeMap.put(projectStore.getModelClass(), projectStore);
        storeMap.put(projectTagStore.getModelClass(), projectTagStore);
        storeMap.put(taskStore.getModelClass(), taskStore);
        storeMap.put(commentStore.getModelClass(), commentStore);
        storeMap.put(imageStore.getModelClass(), imageStore);
        storeMap.put(videoStore.getModelClass(), videoStore);
        storeMap.put(userStore.getModelClass(), userStore);
        storeMap.put(documentStore.getModelClass(), documentStore);

        // 3. Build DataStoreConfigs
        var projectConfig = JpaDataStoreConfig.builder(projectRepository, projectStore).withServices(fieldService, storeMap).build();
        var projectTagConfig = JpaDataStoreConfig.builder(projectTagRepository, projectTagStore).withServices(fieldService, storeMap).build();
        var taskConfig = JpaDataStoreConfig.builder(taskRepository, taskStore).withServices(fieldService, storeMap).build();
        var commentConfig = JpaDataStoreConfig.builder(taskCommentRepository, commentStore).withServices(fieldService, storeMap).build();
        var imageConfig = JpaDataStoreConfig.builder(imageRepository, imageStore).withServices(fieldService, storeMap).build();
        var videoConfig = JpaDataStoreConfig.typed(Video.class, videoRepository, videoStore).withServices(fieldService, storeMap).build();
        var userConfig = JpaDataStoreConfig.builder(userRepository, userStore).withServices(fieldService, storeMap).build();
        var userApiKeyConfig = JpaDataStoreConfig.builder(userApiKeyRepository, createStore(userApiKeyRepository)).withServices(fieldService, storeMap).build();
        var documentConfig = JpaDataStoreConfig.builder(documentRepository, documentStore).withServices(fieldService, storeMap).build();

        var notesConfig = DataStoreConfig.<SimpleMapDataStore.Note, String, JpaRepository<?, ?>>builder()
                .factory(NOTES_KEY)
                .dataStoreInstance(notesStore)
                .fields(Map.of(
                        "title", TextField.<SimpleMapDataStore.Note, String, JpaRepository<?, ?>>builder().build(),
                        "content", TextAreaField.<SimpleMapDataStore.Note, String, JpaRepository<?, ?>>builder().build()
                ))
                .build();

        InternalFormElement<String> build = JpaCollectionElement.builder("route.tasks.labels.comments")
                .field("comments")
                .listFactory(new CommentsCollectionFactory<>("commentText", "user", "createdAt"))
                .dialogFactory(new FormDialogFactory<>())
                .dataStoreConfig(commentConfig)
                .oneToMany(new JpaOneToMany("task"))
                .children(List.of("commentText"))
                .emptyMessage("route.tasks.labels.comments-empty-message")
                .form(JpaFormRoute.builder()
                        .titleField("commentText")
                        .fields(List.of(
                                JpaFormElement.builder("commentText", "route.tasks.labels.comment").build()
                        ))
                        .build())
                .build();

        InternalFormElement build1 = JpaCollectionElement.builder("route.tasks.labels.related-tasks")
                .field("relatedTasks")
                .listFactory(new ListCollectionFactory<>())
                .dialogFactory(new ConnectDialogFactory<>())
                .dataStoreConfig(taskConfig)
                .manyToMany(new JpaManyToMany(taskRepository, "relatedTasks"))
                .children(List.of("title"))
                .emptyMessage("route.tasks.labels.related-tasks-empty-message")
                .titleField("title")
                .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> taskForm = JpaFormRoute.builder()
                .titleField("title")
                .fields(List.of(
                        JpaFormSection.of("route.tasks.sections.details", List.of(
                                JpaFormElement.builder("title", "route.tasks.labels.title").build(),
                                JpaFormElement.builder("description", "route.tasks.labels.description").build()
                        )).build(),
                        JpaFormSection.of("route.tasks.sections.planning", List.of(
                                JpaFormElement.builder("status", "route.tasks.labels.status").build(),
                                JpaFormElement.builder("dueDate", "route.tasks.labels.due_date").build(),
                                JpaFormElement.builder("assignedTo", "route.tasks.labels.assigned_to")
                                        // Without a password, the new user can't sign in yet
                                        .createForm(userConfig, JpaFormRoute.builder()
                                                .titleField("username")
                                                .fields(List.of(
                                                        JpaFormElement.builder("username", "route.profile.labels.username").build(),
                                                        JpaFormElement.builder("firstName", "route.profile.labels.first_name").build(),
                                                        JpaFormElement.builder("lastName", "route.profile.labels.last_name").build()))
                                                .build())
                                        .build()
                        )).build(),
                        build,
                        build1
                ))
                .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> projectForm = JpaFormRoute.builder()
                .titleField("name")
                .helpText("route.projects.help")
                .formValidators(List.of(
                        FormValidator.afterOrEqual("endDate", "startDate", "route.projects.errors.end-before-start")
                ))
                .fields(List.of(
                        JpaFormElement.builder("name", "route.projects.labels.name").build(),
                        JpaFormElement.builder("tagsMulti", "route.projects.labels.tags_multi").build(),
                        JpaFormElement.builder("description", "route.projects.labels.description").span(2).build(),
                        JpaCollectionElement.builder("route.projects.labels.tags_collection")
                                .span(2)
                                .field("projectTags")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(projectTagConfig)
                                .oneToMany(new JpaOneToMany("project"))
                                .children(List.of("tag"))
                                .emptyMessage("route.projects.labels.no_tags")
                                .form(JpaFormRoute.builder()
                                        .titleField("tag")
                                        .fields(List.of(
                                                JpaFormElement.builder("tag", "route.projects.labels.tag").build()
                                        ))
                                        .build())
                                .build()
                ))
                .contextFields(List.of(
                        JpaFormElement.builder("active", "route.projects.labels.active").build(),
                        JpaFormElement.builder("budget", "route.projects.labels.budget").helperText("route.projects.labels.budget.helper").build(),
                        JpaFormElement.builder("startDate", "route.projects.labels.start_date").build(),
                        JpaFormElement.builder("endDate", "route.projects.labels.end_date").build()
                ))
                .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> imageForm = JpaFormRoute.builder()
                .titleField("title")
                .fields(List.of(
                        JpaFormElement.builder("title", "route.images.labels.title").build(),
                        JpaFormElement.builder("url", "route.images.labels.image").build()
                ))
                .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> imageSlideForm = JpaFormRoute.builder()
                .titleField("title")
                .dialogFactory(FormSlideFactory.docked())
                .fields(List.of(
                        JpaFormElement.builder("title", "route.images.labels.title").build(),
                        JpaFormElement.builder("url", "route.images.labels.image").build()
                ))
                .build();

        var videoForm = JpaFormRoute.forEntity(Video.class)
                .titleField("title")
                .field("title", "route.videos.labels.title")
                .field("url", "route.videos.labels.video")
                .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("overview", JpaPageRoute.builder()
                .title("route.overview.title")
                .iconFactory(LAYOUT_DASHBOARD::create)
                .section((context, query) -> new Div(new Anchor("projects-list",
                        UI.getCurrent().getTranslation("route.overview.projects", projectConfig.dataStoreInstance().count()))))
                .section((context, query) -> new Div(new Anchor("open-tasks",
                        UI.getCurrent().getTranslation("route.overview.tasks", taskConfig.dataStoreInstance().count()))))
                .build());
        routes.put("api-keys", JpaPageRoute.builder()
                .title("api-keys.title")
                .iconFactory(LucideIcon.KEY::create)
                .section((context, query) -> new ApiKeysView<>(context))
                .build());
        routes.put("search", JpaSearchRoute.builder()
                .title("route.search.title")
                .iconFactory(SEARCH::create)
                .build());
        routes.put("projects-cards", JpaGridRoute.builder()
                .defaultRoute(true)
                .dataStoreConfig(projectConfig)
                .iconFactory(FACTORY::create)
                .title("route.projects.title-cards")
                .titleField("name")
                .descriptionField("description")
                .writeRoles(roles(ADMIN, MANAGER))
                .actions(List.of(
                        GlobalRouteAction.<String, JpaRepository<?, ?>>builder()
                                .componentFactory(() -> new Button("Global Action"))
                                .handler((context) -> Notification.show("Global Action Clicked"))
                                .build()
                ))
                .form(projectForm)
                .build());
        var projectsList = JpaListRoute.builder()
                .dataStoreConfig(projectConfig)
                .iconFactory(FACTORY::create)
                .title("route.projects.title-list")
                .searchField("name")
                .columns(List.of(
                        JpaFormElement.builder("name", "route.projects.labels.name").avatar(true).build(),
                        JpaFormElement.builder("description", "route.projects.labels.description").build(),
                        JpaFormElement.builder("startDate", "route.projects.labels.start_date").build(),
                        JpaFormElement.builder("endDate", "route.projects.labels.end_date").build()
                ))
                .writeRoles(roles(ADMIN, MANAGER, EDITOR))
                .inlineEditable(true)
                .exportEnabled(true)
                .importEnabled(true)
                .showCountBadge(true)
                .form(projectForm)
                .build()
                .filterableColumns(List.of("name", "description", "startDate", "endDate"));
        routes.put("projects-list", projectsList);
        routes.put("projects-trash", JpaListRoute.builder()
                .dataStoreConfig(projectConfig.trash())
                .iconFactory(LucideIcon.TRASH_2::create)
                .title("route.projects.title-trash")
                .searchField("name")
                .columns(List.of(
                        JpaFormElement.builder("name", "route.projects.labels.name").build(),
                        JpaFormElement.builder("startDate", "route.projects.labels.start_date").build()))
                .writeRoles(roles(ADMIN, MANAGER))
                .build());
        // Opened with the bell
        routes.put("notifications", JpaNotificationsRoute.builder().iconFactory(LucideIcon.BELL::create).build());
        routes.put("settings", JpaSettingsRoute.builder()
                .dataStoreConfig(projectConfig)
                .title("route.settings.title")
                .subtitle("route.settings.subtitle")
                .iconFactory(LucideIcon.SETTINGS::create)
                .writeRoles(roles(ADMIN, MANAGER))
                .sections(List.of(
                        SettingsRoute.SettingsSection.<String>builder()
                                .title("route.settings.section.general")
                                .items(List.of(
                                        SettingsRoute.SettingsItem.<String>builder()
                                                .title("route.projects.labels.name")
                                                .summary("route.settings.project-name.summary")
                                                .field("name")
                                                .build(),
                                        SettingsRoute.SettingsItem.<String>builder()
                                                .title("route.projects.labels.active")
                                                .summary("route.settings.project-active.summary")
                                                .field("active")
                                                .build()
                                ))
                                .build()
                ))
                .build());
        routes.put("tasks-list", JpaListRoute.builder()
                .title("route.tasks.title-list")
                .dataStoreConfig(taskConfig)
                .iconFactory(LucideIcon.LIST_FILTER::create)
                .columns(List.of(
                        JpaFormElement.builder("title", "route.tasks.labels.title").build(),
                        JpaFormElement.builder("status", "route.tasks.labels.status").build(),
                        JpaFormElement.builder("assignedTo", "route.tasks.labels.assigned_to").build(),
                        JpaFormElement.builder("dueDate", "route.tasks.labels.due_date").build()
                ))
                .filterBuilderEnabled(true)
                .form(taskForm)
                .build());
        routes.put("open-tasks", JpaKanbanRoute.builder()
                .iconFactory(CLIPBOARD_LIST::create)
                .dataStoreConfig(taskConfig)
                .title("route.open-tasks.title")
                .titleField("title")
                .descriptionField("description")
                .columnField("status")
                .details(List.of(
                        JpaFormElement.builder("dueDate", "route.tasks.labels.due_date").build(),
                        JpaFormElement.builder("assignedTo", "route.tasks.labels.assigned_to").build()))
                .rowIndexField("rowIndex")
                .titleField("title")
                .searchField("title")
                .writeRoles(roles(ADMIN, MANAGER, EDITOR, VIEWER))
                .form(taskForm)
                .build());
        routes.put("done-tasks", JpaMasterDetailRoute.builder()
                .iconFactory(CIRCLE_CHECK::create)
                .dataStoreConfig(taskConfig)
                .title("route.done-tasks.title")
                .titleField("title")
                .descriptionField("description")
                .writeRoles(roles(ADMIN, MANAGER))
                .form(taskForm)
                .build());
        var imagesGrid = JpaGridRoute.builder()
                .dataStoreConfig(imageConfig)
                .iconFactory(CAMERA::create)
                .title("route.images-cards")
                .titleField("title")
                .imageField("url")
                .resourceProvider(new LocalImageResourceProvider())
                .writeRoles(roles(ADMIN))
                .form(imageForm)
                .build();
        routes.put("images-grid", imagesGrid);
        routes.put("images-list", JpaListRoute.builder()
                .dataStoreConfig(imageConfig)
                .iconFactory(CAMERA::create)
                .title("route.images-list")
                .searchField("title")
                .columns(List.of(
                        JpaFormElement.builder("url", "route.images.labels.image").build(),
                        JpaFormElement.builder("title", "route.images.labels.title").build()
                ))
                .writeRoles(roles(ADMIN))
                .form(imageForm)
                .build());

        routes.put("images-slide", JpaGridRoute.builder()
                .dataStoreConfig(imageConfig)
                .iconFactory(CAMERA::create)
                .title("route.images-cards")
                .titleField("title")
                .imageField("url")
                .resourceProvider(new LocalImageResourceProvider())
                .writeRoles(roles(ADMIN))
                .form(imageSlideForm)
                .build());

        routes.put("videos-grid", JpaGridRoute.forEntity(Video.class)
                .dataStoreConfig(videoConfig)
                .iconFactory(FILM::create)
                .title("route.videos.title-cards")
                .titleField("title")
                .writeRoles(roles(ADMIN))
                .form(videoForm)
                .build());

        routes.put("videos-list", JpaListRoute.forEntity(Video.class)
                .dataStoreConfig(videoConfig)
                .iconFactory(FILM::create)
                .title("route.videos.title-list")
                .searchField("title")
                .column("title", "route.videos.labels.title")
                .column("url", "route.videos.labels.video")
                .writeRoles(roles(ADMIN))
                .form(videoForm)
                .build());

        routes.put("submenu", JpaSubmenuRoute.builder()
                .iconFactory(MENU::create)
                .dataStoreConfig(projectConfig)
                .title("route.submenu.title")
                .routes(Map.of(
                        "projects", projectsList,
                        "images", imagesGrid))
                .build());

        routes.put("profile", JpaSingleFormRoute.builder()
                .iconFactory(USER::create)
                .dataStoreConfig(userConfig)
                .title("route.profile.title")
                .entityFilterField("id")
                .entityFilterValueProvider(currentUser::id)
                .titleField("username")
                .fields(List.of(
                        JpaFormElement.builder("username", "route.profile.labels.username").build(),
                        JpaFormElement.builder("firstName", "route.profile.labels.first_name").build(),
                        JpaFormElement.builder("lastName", "route.profile.labels.last_name").build(),
                        JpaFormElement.builder("createdAt", "route.profile.labels.created_at").build()
                ))
                .build());

        // Custom in-memory data store example
        routes.put("notes", GridRoute.<SimpleMapDataStore.Note, String, JpaRepository<?, ?>>builder()
                .dataStoreConfig(notesConfig)
                .iconFactory(NOTEBOOK::create)
                .title("route.notes.title")
                .titleField("title")
                .descriptionField("content")
                .form(FormRoute.<SimpleMapDataStore.Note, String, JpaRepository<?, ?>>builder()
                        .titleField("title")
                        .fields(List.of(
                                JpaFormElement.builder("title", "route.notes.labels.title").build(),
                                JpaFormElement.builder("content", "route.notes.labels.content").build()
                        ))
                        .build())
                .build());

        routes.put("calendar", JpaCalendarRoute.builder()
                .title("route.calendar.title")
                .iconFactory(CALENDAR::create)
                .dataStoreConfig(projectConfig)
                .titleField("name")
                .searchField("name")
                .startDateField("startDate")
                .endDateField("endDate")
                .descriptionField("description")
                // The projects of the sample data are from this year
                .initialDate(() -> LocalDate.of(2023, 1, 1))
                .build());

        routes.put("custom", JpaCustomRoute.builder()
                .title("route.custom.title")
                .iconFactory(CODE::create)
                .componentClass(CustomView.class)
                .build());

        routes.put("documents", JpaGridRoute.builder()
                .dataStoreConfig(documentConfig)
                .iconFactory(FILE::create)
                .title("route.documents.title")
                .titleField("title")
                .form(JpaFormRoute.builder()
                        .titleField("title")
                        .fields(List.of(
                                JpaFormElement.builder("title", "route.documents.labels.title").build(),
                                JpaFormElement.builder("pdf", "route.documents.labels.pdf").build()
                        ))
                        .build())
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

        return JpaApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("some_i18n")
                .notificationPanelConfiguration(NotificationPanelConfiguration.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder()
                        .dataStoreConfig(JpaDataStoreConfig.builder(notificationRepository, createStore(notificationRepository))
                                .withServices(fieldService, Map.of()).build())
                        .userField("userId")
                        .messageField("message")
                        .messageParametersField("messageParameters")
                        .timestampField("createdAt")
                        .readStatusField("read")
                        .linkField("link")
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
                        LocalIdentityAndAccessManagement.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder()
                                .dataStoreConfig(userConfig)
                                .roleResolutionStrategy(new FieldBasedRoleResolutionStrategy<>("roles", createStore(roleRepository), "name"))
                                .availableRoles(Roles.builder().roles(roles(ADMIN, MANAGER, EDITOR, VIEWER, GUEST)).build())
                                .defaultReadRoles(roles(ADMIN, MANAGER, EDITOR, VIEWER))
                                .defaultWriteRoles(roles(ADMIN))
                                .signUpEnabled(true)
                                .signUpRole(VIEWER.roleName())
                                .disabledField("disabled")
                                .apiKeys(new ApiKeys<>(userApiKeyConfig, "userId", "keyHash", "title", "createdAt"))
                                .loginView(DemoLoginView.class)
                                .signUpView(SignUpView.class)
                                .username(JpaFormElement.builder("username", "route.profile.labels.username").build())
                                .password(JpaFormElement.builder("passwordHash", "route.profile.labels.password").build())
                                .signUpFields(List.of(
                                        JpaFormElement.builder("firstName", "route.profile.labels.first_name").build(),
                                        JpaFormElement.builder("lastName", "route.profile.labels.last_name").build()
                                ))
                                .build()
                )
                .routes(routes)
                .apiVersions(ApiVersions.startingWith("2026-12-01")
                        .version("2026-12-28", changes -> changes.renameField("tasks", "assignee", "assignedTo")))
                .apiResources(Map.of(
                        "projects", JpaApiResource.builder()
                                .dataStoreConfig(projectConfig)
                                .fields(List.of(
                                        ApiResourceField.of("name"),
                                        ApiResourceField.of("description"),
                                        ApiResourceField.of("budget"),
                                        ApiResourceField.of("tagsMulti", "tags"),
                                        ApiResourceField.of("active"),
                                        ApiResourceField.of("startDate"),
                                        ApiResourceField.of("endDate")))
                                .operations(Set.of(ApiOperation.CREATE, ApiOperation.UPDATE, ApiOperation.DELETE))
                                .writeRoles(roles(ADMIN, MANAGER))
                                .build(),
                        "tasks", JpaApiResource.builder()
                                .dataStoreConfig(taskConfig)
                                .fields(List.of(
                                        ApiResourceField.of("title"),
                                        ApiResourceField.of("status"),
                                        ApiResourceField.of("assignedTo"),
                                        ApiResourceField.of("dueDate"),
                                        ApiResourceField.readOnly("updatedAt", "updatedAt")))
                                .build()))
                .selects(new Selects(Map.of("task-status", taskStatuses, "project-tags", projectTags)))
                .build();
    }
}
