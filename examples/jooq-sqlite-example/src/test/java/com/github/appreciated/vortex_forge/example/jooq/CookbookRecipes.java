package com.github.appreciated.vortex_forge.example.jooq;

import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.security.CurrentUser;
import com.github.appreciated.vortex_forge.core.ui.actions.MultiEntityRouteAction;
import com.github.appreciated.vortex_forge.core.ui.actions.SingleEntityRouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.ConnectDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormSlideFactory;
import com.github.appreciated.vortex_forge.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.*;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqTenantDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqManyToMany;
import com.github.appreciated.vortex_forge.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static com.github.appreciated.vortex_forge.jooq.models.Tables.*;

/**
 * The code of docs/COOKBOOK.md, so that the compiler checks it. {@link CookbookTest} compares both.
 */
@SuppressWarnings("unused")
class CookbookRecipes {
    private DSLContext dsl;
    private CurrentUser currentUser;
    private Supplier<Integer> currentProject;
    private VortexTransactions transactions;
    private ReflectionService<TableField<?, ?>> reflectionService;
    private DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> projectsConfig, tasksConfig, usersConfig, projectTagsConfig, changeLogConfig;
    private FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> projectForm, taskForm, tagForm;

    void visibleRecords() {
        var store = new JooqDataStore<>(TASKS.getRecordType(), dsl, new DataStoreHooks<>(),
                () -> TASKS.ASSIGNED_TO.eq(currentUser.<Integer>id()));
    }

    Object createMissing() {
        return JooqFormRoute.builder()
                .titleField(TASKS.TITLE)
                .fields(List.of(
                        JooqFormElement.of(TASKS.TITLE, "route.tasks.labels.title").build(),
                        JooqFormElement.of(TASKS.ASSIGNED_TO, "route.tasks.labels.assigned_to")
                                .createForm(usersConfig, JooqFormRoute.builder()
                                        .titleField(USERS.USERNAME)
                                        .fields(List.of(JooqFormElement.of(USERS.USERNAME, "route.profile.labels.username").build()))
                                        .build())
                                .build()))
                .build();
    }

    void tenants() {
        var store = new JooqTenantDataStore<>(PROJECT_TAGS.getRecordType(), dsl, PROJECT_TAGS.PROJECT_ID, currentProject::get);
    }

    Object myTasks() {
        return JooqKanbanRoute.builder()
                .dataStoreConfig(tasksConfig)
                .title("route.my-tasks.title")
                .titleField(TASKS.TITLE)
                .columnField(TASKS.STATUS)
                .filter(DynamicRouteFilter.<TableField<?, ?>>builder()
                        .field(TASKS.ASSIGNED_TO)
                        .valueProvider(currentUser::id)
                        .build())
                .form(taskForm)
                .build();
    }

    void hooks() {
        var hooks = DataStoreHooks.<ProjectsRecord>builder()
                .beforeCreate(project -> project.setCreatedAt(LocalDateTime.now()))
                .beforeUpdate(project -> {
                    if (Boolean.FALSE.equals(project.getActive())) {
                        throw HookValidationException.ofKey("projects.errors.inactive");
                    }
                })
                .build();
        var store = new JooqDataStore<>(PROJECTS.getRecordType(), dsl, hooks);
    }

    void auditLog() {
        var auditLog = AuditLog.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(changeLogConfig)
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
        var hooks = DataStoreHooks.<UsersRecord>builder()
                .afterChange(auditLog.<UsersRecord>of("users").withoutValuesOf(USERS.PASSWORD_HASH.getName()))
                .build();
        var store = new JooqDataStore<>(USERS.getRecordType(), dsl, hooks);
    }

    void trash() {
        var store = new JooqDataStore<>(PROJECTS.getRecordType(), dsl).withTrash(PROJECTS.DELETED_AT);
        store.trash().purge(LocalDateTime.now().minusDays(30));
    }

    Object trashList() {
        return JooqListRoute.builder()
                .dataStoreConfig(projectsConfig.trash())
                .title("route.projects.title-trash")
                .columns(List.of(JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").build()))
                .build();
    }

    Object formValidators() {
        return JooqFormRoute.builder()
                .titleField(PROJECTS.NAME)
                .fields(List.of(
                        JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").build(),
                        JooqFormElement.of(PROJECTS.START_DATE, "route.projects.labels.start_date").build(),
                        JooqFormElement.of(PROJECTS.END_DATE, "route.projects.labels.end_date").build()))
                .formValidators(List.of(
                        FormValidator.afterOrEqual(PROJECTS.END_DATE, PROJECTS.START_DATE, "route.projects.errors.end-before-start"),
                        FormValidator.unique(projectsConfig.dataStoreInstance(), PROJECTS.NAME, "route.projects.errors.name-taken")))
                .build();
    }

    Object formLogic() {
        return JooqFormRoute.builder()
                .titleField(TASKS.TITLE)
                .fields(List.of(
                        JooqFormElement.of(TASKS.TITLE, "route.tasks.labels.title").build(),
                        JooqFormElement.of(TASKS.ASSIGNED_TO, "route.tasks.labels.assigned_to").build(),
                        JooqFormElement.of(TASKS.DUE_DATE, "route.tasks.labels.due_date").build()))
                .formLogic(FormLogic.typed((binder, fields, task, context) -> {
                    Runnable update = () -> fields.setVisible(TASKS.DUE_DATE, !fields.requireValueField(TASKS.ASSIGNED_TO).isEmpty());
                    fields.onChange(TASKS.ASSIGNED_TO, update);
                    update.run();
                }))
                .build();
    }

    Object lockedRecords() {
        return JooqFormRoute.forTable(TASKS)
                .titleField(TASKS.TITLE)
                .field(TASKS.TITLE, "route.tasks.labels.title")
                .field(TASKS.STATUS, "route.tasks.labels.status")
                .editableWhen(task -> task.getStatus() != Status.CLOSED)
                .build();
    }

    void workflow() {
        var workflow = StateWorkflow.<Status, TasksRecord>builder()
                .transition(Status.OPEN, Status.WORK_IN_PROGRESS, step -> step
                        .check(change -> {
                            if (change.context().getAssignedTo() == null) {
                                throw HookValidationException.forFieldKey(TASKS.ASSIGNED_TO, "tasks.errors.assignee-missing");
                            }
                        }))
                .transition(Status.WORK_IN_PROGRESS, Status.CLOSED, step -> step
                        .action(change -> transactions.afterCommit(() -> notifyAssignee(change.context()))))
                .build();

        var store = JooqWorkflowDataStore.of(
                new JooqDataStore<>(TASKS.getRecordType(), dsl), TASKS.STATUS, workflow, transactions);
    }

    Object recordAction() {
        return SingleEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                .componentFactory(() -> {
                    var button = new Button();
                    button.setText(button.getTranslation("tasks.actions.close"));
                    return button;
                })
                .visibleWhen(task -> task.get(TASKS.STATUS) != Status.CLOSED)
                .handler(context -> context.updateSelected(TasksRecord.class, task -> task.setStatus(Status.CLOSED)))
                .build();
    }

    Object bulkAction() {
        return MultiEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                .componentFactory(() -> {
                    var button = new Button();
                    button.setText(button.getTranslation("tasks.actions.close"));
                    return button;
                })
                .confirmTitleKey("tasks.actions.close.title")
                .confirmMessageKey("tasks.actions.close.message")
                .eachEntity((task, context) -> {
                    task.set(TASKS.STATUS, Status.CLOSED);
                    tasksConfig.dataStoreInstance().updateRecord(task);
                })
                .build();
    }

    Object dockedForm() {
        return JooqFormRoute.builder()
                .dialogFactory(FormSlideFactory.docked())
                .titleField(TASKS.TITLE)
                .fields(List.of(
                        JooqFormElement.of(TASKS.TITLE, "route.tasks.labels.title").build(),
                        JooqFormElement.of(TASKS.DESCRIPTION, "route.tasks.labels.description").build()))
                .build();
    }

    Object oneToMany() {
        return JooqCollection.builder()
                .label("route.projects.labels.tags_collection")
                .field(PROJECT_TAGS.TAG)
                .listFactory(new ListCollectionFactory<>())
                .dialogFactory(new FormDialogFactory<>())
                .dataStoreConfig(projectTagsConfig)
                .oneToMany(new JooqOneToMany(PROJECT_TAGS.PROJECT_ID))
                .children(List.of(PROJECT_TAGS.TAG))
                .emptyMessage("route.projects.labels.no_tags")
                .form(tagForm)
                .build();
    }

    Object manyToMany() {
        return JooqCollection.builder()
                .label("route.tasks.labels.related-tasks")
                .field(TASKS.TITLE)
                .listFactory(new ListCollectionFactory<>())
                .dialogFactory(new ConnectDialogFactory<>())
                .dataStoreConfig(tasksConfig)
                .manyToMany(new JooqManyToMany(
                        TASK_HAS_TASK.TASK_ID, TASK_HAS_TASK.RELATED_TASK_ID, TASKS.ID, TASK_HAS_TASK))
                .children(List.of(TASKS.TITLE))
                .titleField(TASKS.TITLE)
                .emptyMessage("route.tasks.labels.related-tasks-empty-message")
                .build();
    }

    Object dashboard() {
        return JooqPageRoute.builder()
                .title("route.overview.title")
                .defaultRoute(true)
                .section((context, query) -> new Span(String.valueOf(
                        dsl.fetchCount(TASKS, TASKS.DUE_DATE.lt(LocalDate.now())))))
                .build();
    }

    Object ownView() {
        return JooqListRoute.builder()
                .dataStoreConfig(projectsConfig)
                .title("route.projects.title-list")
                .searchField(PROJECTS.NAME)
                .columns(List.of(JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").build()))
                .form(JooqCustomViewFactoryRoute.builder()
                        .dataStoreConfig(projectsConfig)
                        .title("route.projects.title-list")
                        .titleField(PROJECTS.NAME)
                        .contextualViewFactory((record, support) -> {
                            var project = (ProjectsRecord) record;
                            var edit = new Button(support.text("button.edit.title"),
                                    event -> support.navigateToRecord("projects", project.getId() + "/edit"));
                            edit.setVisible(support.canWrite(record));
                            return new VerticalLayout(new H2(project.getName()), edit);
                        })
                        .form(projectForm)
                        .routes(Map.of("edit", projectForm))
                        .build())
                .build();
    }

    Object nestedList() {
        return JooqListRoute.builder()
                .parentRouteName("projects")
                .parentRouteField(PROJECT_TAGS.PROJECT_ID)
                .dataStoreConfig(projectTagsConfig)
                .title("route.projects.labels.tags_collection")
                .searchField(PROJECT_TAGS.TAG)
                .columns(List.of(JooqFormElement.of(PROJECT_TAGS.TAG, "route.projects.labels.tag").build()))
                .form(tagForm)
                .build();
    }

    void severalTables(VortexDataStore<TableField<ProjectsRecord, ?>, ProjectsRecord> projects, VortexDataStore<TableField<ProjectTagsRecord, ?>, ProjectTagsRecord> tags) {
        transactions.executeWithoutResult(() -> {
            var project = projects.newInstance();
            project.setName("Website");
            projects.insertRecord(project);

            var tag = tags.newInstance();
            tag.setProjectId(project.getId());
            tag.setTag("internal");
            tags.insertRecord(tag);
        });
    }

    private void notifyAssignee(TasksRecord task) {}
}
