# Vortex Forge Core

Core framework module: configuration models, dynamic Vaadin Flow routes, UI factories, form binding, startup validation, transactions, and state workflows.

Back to the [main README](../README.md).

## Terminology

- **DataStore** (`VortexDataStore`): CRUD abstraction for one table/entity, with its configured **Fields**.
- **Route** (`RouteRenderer`): A view or menu entry (grid, cards, Kanban, calendar, form, etc.) rendered by a `VortexRouteFactory`.
- **Form** (`FormRoute`, `MultiFormRoute`, `SingleFormRoute`): Edits records via bound **Elements** (`FormElement`, `Collection`).

## Routes

| Route | Purpose |
| --- | --- |
| `GridRoute` / `ListRoute` | Filterable grid or scrollable card list (`CardFactory`). |
| `KanbanRoute` | Drag-and-drop board with static/dynamic workflows, optional `parentRouteName`/`parentRouteField` scoping, `rowIndexField` manual ordering, and `details` such as the priority, due date or assignee on the cards. |
| `StoryMapRoute` | 2D matrix (backbone columns × release slices) with drag-and-drop and per-cell quick creation. |
| `TreeGridRoute` | Hierarchical tree table for self-referencing entities with per-row child creation. |
| `CalendarRoute` | Period-loaded calendar with slot-click pre-filling (`FormDialogPayload`). Opens the current month unless `initialDate(...)` supplies another date. `filterToggle(...)` adds filters that users switch on and off. Index the start field. |
| `MasterDetailRoute` | Split view with master list on the left and detail panel on the right. |
| `FormRoute` / `MultiFormRoute` / `SingleFormRoute` | Record editing, multi-section forms, or root-level single-record forms. Use `FormSlideFactory` for slide-out side panels. |
| `SubmenuRoute` | Nested menu groups. Up to 1000px wide, it shows either the menu or the opened route, as `MasterDetailRoute` does with its list. |
| `SearchRoute` | Global search across configured routes, opened in the header or with Ctrl+K. Results show the title field and, for lists, the next two columns. A `SearchTarget` chooses other fields or replaces the search; `minSearchLength` ignores shorter texts. |
| `NotificationsRoute` | All notifications of the user, as `notificationPanelConfiguration(...)` describes them. The bell links to it under any path; it is hidden in the menu by default. |
| `SingleComponentRoute` | Full-page single-field editor. |
| `CustomRoute` / `CustomViewFactoryRoute` | Custom Vaadin views; set `form` on `CustomViewFactoryRoute` to enable the list's **Create** button, and `scopedSidebar(true)` to switch the left drawer to a record-scoped menu of its child `routes`. |
| `PageRoute` | Composable custom sections created on each navigation; `publicAccess(true)` allows guest access. |

## Input Types & UI Building Blocks

- **Inputs**: `TextField`, `TextAreaField`, `PasswordField`, `EmailField`, `IntegerField`, `DoubleField`, `BigDecimalField`, `CheckboxField`, `DateField`, `DateTimePickerField` (set `moment(true)` for timestamps such as creation times that are shown in the browser's time zone), `SelectField`, `MultiSelectField`, `MultiSelectValueField`, `MarkDownField`, `ImageField`, `VideoField`, `PdfField`, `FileField`, `NumericIdField`, `StringIdField`.
- **Relationships**:
  - `ReferenceField`: Many-to-One picker. Use `dependsOn` + `matching` to filter options by another form field (UI-only; enforce with hooks or DB constraints). Set `createForm` on its form element to let users create a missing record from the input. `orderField` sorts the offered records, `searchFields` adds fields to find the typed text in, `minSearchLength` spares the database searches for one or two letters, and `search` replaces the search, for example with a ranking of your database. Only the visible page is read.
  - `Collection`: Inline One-to-Many (lazy-loaded) or Many-to-Many lists with `form` and optional `listFactory`.
- **Actions**: `GlobalRouteAction` (view header), `SingleEntityRouteAction` (record form/dialog, receives stored record; use `context.updateSelected(...)`), `MultiEntityRouteAction` (rows selected in a list).
- **Components & Services**: `FormDialogFactory`, `ConnectDialogFactory`, `DefaultRouterLayout` (configurable `Application.menuWidth` and `Application.dockWidth`; users can drag-resize both the navigation drawer and docked forms, persisted in cookies), `CardFactory`, `NotificationPanel` (supports `userField`, `linkField` and i18n `NotificationParameters`), `CurrentUser` (`currentUser::id`), `FieldValidator`, `VortexIconSet` (override any built-in core icon via `Application.builder().iconSet(...)`).

## Lifecycle Hooks

Intercept writes via `DataStoreHooks` on the datastore. Throw `HookValidationException.ofKey("my.key")` in `before*` hooks to reject creates, updates, or deletes with a translated message:

```java
var hooks = DataStoreHooks.<MyRecord>builder()
        .beforeCreate(this::validate)
        .afterCreate(this::notify)
        .beforeUpdate(this::checkPermission)
        .build();
```

The write and its hooks share one transaction, so an exception in any of them undoes everything, including what hooks wrote to other datastores. Use `VortexTransactions.afterCommit` for anything that can't be undone, such as sending an email.

`afterChange` hooks get the stored values before and after every change. An [`AuditLog`](../docs/COOKBOOK.md#record-who-changed-what) uses them to record who changed what, also through the API, and forms show it as the history of the record. `withTrash` of a datastore [keeps deleted records](../docs/COOKBOOK.md#let-users-restore-deleted-records), so that users can restore them.

## Architecture & Type Safety

`VortexConfigurationProvider` returns the `Application` model → `VortexConfigService` exposes it → `DynamicRouteGenerator` registers routes in Vaadin → `InternalDynamicRoute` resolves URLs to `VortexRouteFactory` instances → all writes go through `VortexDataStore` (see [JPA](../jpa/README.md) and [jOOQ](../jooq/README.md)).

Checks happen at three stages:
- **Compile time**: Route/field builders, datastore wiring, `ApplicationRole` enums, and (with jOOQ) generated table/column references.
- **Startup**: `FieldValidationStrategy`, `ConfigurationConsistencyValidator`, and `WorkflowDataStore` fail startup on unknown fields, field/input type mismatches, unknown select keys, undeclared IAM roles, or workflow stores without conditional update support. Missing i18n keys log warnings.
- **Runtime**: `DataBinder`, validators, route factories, and `WorkflowDataStore` validate erased runtime types and fail fast with descriptive `IllegalStateException` messages instead of raw `ClassCastException`s.

## Transactions & Concurrent Edits

- **Multi-store transactions**: Inject `VortexTransactions` (`execute`, `executeWithoutResult`, `afterCommit` for side effects like email).
- **Conditional updates**: Both [jOOQ](../jooq/README.md) and [JPA](../jpa/README.md) datastores implement `updateRecordByIdIfUnchanged` in a single atomic database update (used e.g. by [Ridgeline](../examples/ridgeline/README.md) for stock checks).
- **Lost-update protection**: Built-in JPA and jOOQ datastores guard edit routes, multi-form routes, and edit dialogs inside a serializable transaction (`guardFormUpdate`). If the record changed or was deleted after opening, edits stay visible and the user is asked to reload before retrying.

## <a name="state-workflows">State Workflows</a>

Define transitions, checks, and actions once:

```java
var workflow = StateWorkflow.<Status, Task>builder()
        .transition(Status.DRAFT, Status.REVIEW, step -> step.check(this::requireAssignee))
        .transition(Status.REVIEW, Status.DONE, step -> step
                .check(this::requireApproval)
                .action(this::notifyAssignee))
        .build();
```

Bind to a datastore's state field and pass the wrapper as `dataStoreInstance`:
- **jOOQ**: `JooqWorkflowDataStore.of(new JooqDataStore<>(TaskRecord.class, dsl), TASK.STATUS, workflow, transactions)`
- **JPA**: `JpaWorkflowDataStore.of(new JpaRepositoryDataStore<>(taskRepository, annotations), "status", Task::getStatus, workflow, transactions)`
- **Custom**: `WorkflowDataStore.builder()` (requires `updateRecordByIdIfUnchanged` and `supportsConditionalUpdate`).

Forms, actions, APIs, and Kanban boards all share the workflow; the state write and transition actions commit together. Use `DynamicStateWorkflow` when transitions are stored in a table (see [Relayboard](../examples/relayboard/README.md)).
