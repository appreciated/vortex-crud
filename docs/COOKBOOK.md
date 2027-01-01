# Configuration Cookbook

Short recipes for common tasks. Back to the [main README](../README.md).

The recipes use the tables of the [jOOQ example](../examples/jooq-sqlite-example), and its tests compile them. `CookbookTest` fails when this page and [CookbookRecipes.java](../examples/jooq-sqlite-example/src/test/java/com/github/appreciated/vortex_forge/example/jooq/CookbookRecipes.java) differ, so change both. For [JPA](#the-same-with-jpa), only names change.

- [Show users only their own records](#show-users-only-their-own-records)
- [Separate the records of several tenants](#separate-the-records-of-several-tenants)
- [Add a "my tasks" page](#add-a-my-tasks-page)
- [Check records before they are saved](#check-records-before-they-are-saved)
- [Check fields against each other in a form](#check-fields-against-each-other-in-a-form)
- [Show a field only when it is needed](#show-a-field-only-when-it-is-needed)
- [Lock records that are finished](#lock-records-that-are-finished)
- [Allow only certain status changes](#allow-only-certain-status-changes)
- [Add a button to a record](#add-a-button-to-a-record)
- [Change many records at once](#change-many-records-at-once)
- [Edit records beside the list](#edit-records-beside-the-list)
- [Edit child records in the form of their parent](#edit-child-records-in-the-form-of-their-parent)
- [Build a dashboard](#build-a-dashboard)
- [Show a record in your own view](#show-a-record-in-your-own-view)
- [Nest a list below a record](#nest-a-list-below-a-record)
- [Change several tables together](#change-several-tables-together)
- [The same with JPA](#the-same-with-jpa)
- [Publish an API, sign in users, write tests](#publish-an-api-sign-in-users-write-tests)

## Show users only their own records

Pass a condition to the datastore. It applies to every read, update and deletion, in all routes and APIs, so no route can forget it.

```java
var store = new JooqDataStore<>(TASKS.getRecordType(), dsl, new DataStoreHooks<>(),
        () -> TASKS.ASSIGNED_TO.eq(currentUser.<Integer>id()));
```

The condition is evaluated on each access and has no user in background tasks. Give those their own datastore without it. New records aren't checked, so set the owner in a `beforeCreate` hook.

See it in [Mergeyard](../examples/mergeyard/README.md), where users only see repositories they have access to.

## Separate the records of several tenants

For multi-tenancy in a shared database, here with projects as tenants, bind each datastore to the column with the tenant.

```java
var store = new JooqTenantDataStore<>(PROJECT_TAGS.getRecordType(), dsl, PROJECT_TAGS.PROJECT_ID, currentProject::get);
```

Only records of the current tenant can be read, changed or deleted. New ones get the tenant, and references to records of other tenants are rejected. Without a tenant every access fails, so a background task has to name one.

Take the tenant from the account of the user, never unchecked from a header or URL. Custom queries have to filter by tenant themselves.

See it in [Slotwell](../examples/slotwell/README.md#multi-tenancy), where staff and API keys belong to a company, and guests get it from the public link.

## Add a "my tasks" page

A filter limits one page and is no access control. Use it when users may see the other records elsewhere.

```java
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
```

Use `StaticRouteFilter` for a fixed value. The configuration is built once at startup, so everything that depends on the user or the time belongs into a callback such as `valueProvider`.

## Check records before they are saved

Rules that must always hold belong into a hook of the datastore. They apply to forms, actions, boards and APIs alike.

```java
var hooks = DataStoreHooks.<ProjectsRecord>builder()
        .beforeCreate(project -> project.setCreatedAt(LocalDateTime.now()))
        .beforeUpdate(project -> {
            if (Boolean.FALSE.equals(project.getActive())) {
                throw HookValidationException.ofKey("projects.errors.inactive");
            }
        })
        .build();
var store = new JooqDataStore<>(PROJECTS.getRecordType(), dsl, hooks);
```

The form shows the translated text of the key at its top. `HookValidationException.forFieldKey(PROJECTS.NAME, ...)` marks a single field instead.

## Record who changed what

Add an `AuditLog` to the datastore. It saves every change with the old and new values in the same transaction, no matter whether it came from a form, a board, a workflow or the API. The form gets a button with the history of the record. It shows the fields of the form; set `onlyInHistory(true)` on an element if the form should not have an input for it, such as a status that only actions change.

```java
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
```

Create the table like `change_log` in the [example](../examples/jooq-sqlite-example/src/main/resources/db/changelog/V1.sql). `withoutValuesOf` records only that a secret has changed. Changes through the API belong to the owner of the key, and the optional `apiKey` also records which key it was. The history shows a user the fields they can see in the form, and only mentions changes of others. Queries that write directly and records in collections of their own are not part of it.

## Let users restore deleted records

With `withTrash`, deleting a record only sets a nullable timestamp. Lists, search, references and the API leave it out.

```java
var store = new JooqDataStore<>(PROJECTS.getRecordType(), dsl).withTrash(PROJECTS.DELETED_AT);
```

A list of `trash()` shows the deleted records, with buttons to restore them or to delete them for good.

```java
return JooqListRoute.builder()
        .dataStoreConfig(projectsConfig.trash())
        .title("route.projects.title-trash")
        .columns(List.of(JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").build()))
        .build();
```

To empty the trash regularly, call `purge` in a scheduled task. With multi-tenancy, it needs a datastore without a tenant.

```java
store.trash().purge(LocalDateTime.now().minusDays(30));
```

Delete hooks run when a record is moved to the trash, and update hooks when it is restored. Custom queries have to leave out deleted records themselves. Unique values stay taken unless the index is limited to `WHERE deleted_at IS NULL`.

## Check fields against each other in a form

Form validators only run in forms. They are the shortest way to give feedback on several fields.

```java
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
```

`unique` only helps the user. Two people can still save the same name at the same moment, so add a unique constraint to the database as well.

## Create a missing record while choosing it

With `createForm`, the input of a reference gets a button for a new record. Typing a name that doesn't exist yet opens the same form with the name filled in. The new record is selected once it is saved.

```java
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
```

Only users who may write with this form see the button. Give the form `writeRoles` if they differ from the default. See it in [Slotwell](../examples/slotwell/README.md), where staff add a customer while booking.

## Show a field only when it is needed

`FormLogic` gets the finished form with its components.

```java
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
```

See it in [Slotwell](../examples/slotwell/README.md), whose appointment form reacts to the chosen service.

## Lock records that are finished

The typed builder `forTable` checks at compile time that all fields belong to the table.

```java
return JooqFormRoute.forTable(TASKS)
        .titleField(TASKS.TITLE)
        .field(TASKS.TITLE, "route.tasks.labels.title")
        .field(TASKS.STATUS, "route.tasks.labels.status")
        .editableWhen(task -> task.getStatus() != Status.CLOSED)
        .build();
```

This makes the form read-only. If APIs or actions could change the record too, reject the change in a `beforeUpdate` hook.

## Allow only certain status changes

Define the transitions once and bind them to the datastore. Forms, actions, APIs and Kanban boards then follow them.

```java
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
```

Actions run in the transaction of the change. Send emails in `afterCommit`, so that nobody gets one for a change that was rolled back. Use `DynamicStateWorkflow` if users edit the transitions themselves, as in [Relayboard](../examples/relayboard/README.md).

## Add a button to a record

```java
return SingleEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
        .componentFactory(() -> {
            var button = new Button();
            button.setText(button.getTranslation("tasks.actions.close"));
            return button;
        })
        .visibleWhen(task -> task.get(TASKS.STATUS) != Status.CLOSED)
        .handler(context -> context.updateSelected(TasksRecord.class, task -> task.setStatus(Status.CLOSED)))
        .build();
```

Add it with `.actions(List.of(...))` to the form. `updateSelected` writes through the datastore, so hooks and workflows apply. `GlobalRouteAction` adds a button to the header of a page instead.

## Change many records at once

A `ListRoute` with this action lets users select several rows.

```java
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
```

Records that can't be changed are counted and reported, the others are saved.

## Edit records beside the list

```java
return JooqFormRoute.builder()
        .dialogFactory(FormSlideFactory.docked())
        .titleField(TASKS.TITLE)
        .fields(List.of(
                JooqFormElement.of(TASKS.TITLE, "route.tasks.labels.title").build(),
                JooqFormElement.of(TASKS.DESCRIPTION, "route.tasks.labels.description").build()))
        .build();
```

In a narrow window the form opens as a dialog. Set the width and the breakpoint with `FormSlideFactory.docked("420px", 1000)`.

## Edit child records in the form of their parent

A collection shows the records that point to the opened one.

```java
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
```

```java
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
```

The second one connects existing records through a join table. Add the collections to the `fields` of the form.

## Build a dashboard

The sections of a `PageRoute` are plain Vaadin components and are created on every visit.

```java
return JooqPageRoute.builder()
        .title("route.overview.title")
        .defaultRoute(true)
        .section((context, query) -> new Span(String.valueOf(
                dsl.fetchCount(TASKS, TASKS.DUE_DATE.lt(LocalDate.now())))))
        .build();
```

Dashboards may read with jOOQ or JPA directly, which skips `visibleRecords`, so apply your access rules in the query. Never load a whole table to count or sort it in Java.

## Show a record in your own view

`CustomViewFactoryRoute` replaces the generated form of a list. With a `form`, the list keeps its **Create** button.

```java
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
```

`support` also gives access to the datastore and to transactions. Use `CustomRoute` for a page without a record and `scopedSidebar(true)` for a menu that belongs to the record.

## Nest a list below a record

The URL `projects/5/tags` shows the tags of project 5, and new tags belong to it.

```java
return JooqListRoute.builder()
        .parentRouteName("projects")
        .parentRouteField(PROJECT_TAGS.PROJECT_ID)
        .dataStoreConfig(projectTagsConfig)
        .title("route.projects.labels.tags_collection")
        .searchField(PROJECT_TAGS.TAG)
        .columns(List.of(JooqFormElement.of(PROJECT_TAGS.TAG, "route.projects.labels.tag").build()))
        .form(tagForm)
        .build();
```

Put it into the `routes` of the record's `CustomViewFactoryRoute`, whose own route is named `projects`.

## Change several tables together

Inject `VortexTransactions` and write through the datastores. Either everything is saved or nothing.

```java
transactions.executeWithoutResult(() -> {
    var project = projects.newInstance();
    project.setName("Website");
    projects.insertRecord(project);

    var tag = tags.newInstance();
    tag.setProjectId(project.getId());
    tag.setTag("internal");
    tags.insertRecord(tag);
});
```

If two users could take the last item at the same time, use `updateRecordByIdIfUnchanged`, as [Ridgeline](../examples/ridgeline/README.md) does for its stock.

## The same with JPA

| jOOQ | JPA |
| --- | --- |
| `JooqListRoute`, `JooqFormRoute`, `JooqPageRoute`, … | `JpaListRoute`, `JpaFormRoute`, `JpaPageRoute`, … |
| `forTable(TASKS)` | `forEntity(Task.class)` |
| `TASKS.TITLE` | `"title"`, the name of the property |
| `JooqFormElement.of(TASKS.TITLE, "label")` | `JpaFormElement.builder("title", "label")` |
| `new JooqDataStore<>(TASKS.getRecordType(), dsl, hooks, condition)` | `new JpaRepositoryDataStore<>(taskRepository, annotations, hooks, specification)` |
| `() -> TASKS.ASSIGNED_TO.eq(currentUser.id())` | `(task, query, builder) -> builder.equal(task.get("assignedTo"), currentUser.id())` |
| `JooqWorkflowDataStore.of(store, TASKS.STATUS, workflow, transactions)` | `JpaWorkflowDataStore.of(store, "status", Task::getStatus, workflow, transactions)` |

[ExampleJpaConfiguration](../examples/jpa-sqlite-example/src/main/java/com/github/appreciated/vortex_forge/example/jpa/ExampleJpaConfiguration.java) configures the same application as the jOOQ example.

## Publish an API, sign in users, write tests

These have their own pages: [REST and GraphQL](../api/README.md), [security](../security/README.md) and [test helpers](../test/README.md).
