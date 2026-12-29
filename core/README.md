# vortex-crud Core

Core framework module containing the configuration models, dynamic Vaadin Flow route generation, UI factories, form binding, startup validation, transactions, and state workflows.

Back to the [main README](../README.md).

## Terminology

- **Data Store**: An abstraction layer (similar to a Spring Repository or DAO) that manages data for a single database table.
  - **Field**: Represents a database column as a child component of the data store.
- **Route**: Defines navigational paths and display configurations (e.g., grids, lists, or Kanban boards). Routes are linked to specific data stores to fetch and display data.
  - **Form**: A specialized type of route that includes elements for creating or editing data. It can interact with one or multiple data stores, depending on the elements it contains.
    - **Element**: A UI field within the form, serving as a child component that binds to a specific field in the data store.

## Routes & Listing Data

The main point of `vortex-crud` is that it decouples rendering from data. Multiple route renderer types are provided:

### Grid
Displays data in a card-based grid layout with filtering and navigation.
<img width="600px" src="../img/screenshot-grid-view.png">

### Cards
List view with scrollable card display for browsing entities.
<img width="600px" src="../img/screenshot-card-view.png">

### Kanban
Kanban board with drag-and-drop support and static/dynamic workflow transition rules. Below another record, `parentRouteName` and `parentRouteField` limit a board or list to the records of that parent. With `rowIndexField`, an integer column, users can also order the cards within a column by hand.
<img width="600px" src="../img/screenshot-kanban-view.png">

### Story Map
2D User Story Map matrix crossing horizontal backbone columns (e.g., Milestones/Epics) with vertical release slices (e.g., Sprints), with drag-and-drop and per-cell quick creation.
<img width="600px" src="../img/screenshot-story-map-view.png">

### TreeGrid
Hierarchical tree table for self-referencing entities (e.g., Projects & Subprojects, Tasks & Subtasks / Work Breakdown Structures) with expandable nodes and per-row child creation.
<img width="600px" src="../img/screenshot-tree-grid-view.png">

### Calendar
Interactive calendar view for scheduling date/time-based entities with slot click pre-filling via `FormDialogPayload`. It only loads the entries of the visible period, so an index on the start field pays off. With JPA, the repository also has to extend `JpaSpecificationExecutor`. With JPA on SQLite, add `?date_class=TEXT` to the URL of the database, or Hibernate stores times as numbers.
<img width="600px" src="../img/screenshot-calendar-view.png">

### Master-Detail
Split view with a master list on the left and detail panel on the right.
<img width="600px" src="../img/screenshot-master-detail-view.png">

### Form
Standard form view for creating and editing entities.
<img width="600px" src="../img/screenshot-form-view.png">

### Additional Route Types

- **Form Slide**: Form displayed in a slide-out side panel. Configured via `FormRoute` (`JooqFormRoute`/`JpaFormRoute`) with `dialogFactory(new FormSlideFactory<>())`.
- **Single Form**: Allows form routes to function as root routes for editing a specific entity instance (e.g., user profile editing). Configured via `SingleFormRoute`.
- **Multi-Form**: Handles multiple forms in a single route configuration, enabling multi-step or multi-entity editing workflows. Configured via `MultiFormRoute`.
- **Submenu**: Creates nested menu structures for hierarchical navigation, grouping related routes (`SubmenuRoute`).
- **Search**: Global search results view aggregating results from configured routes (`SearchRoute`).
- **Single Component**: Route displaying a single full-page input component, useful for document editing (`SingleComponentRoute`).
- **Custom**: Integrates custom Vaadin components/views into the routing system (`CustomRoute`).
  - Use `CustomViewFactoryRoute` as the detail page of a list. Set its `form` to the form for new records, otherwise the list has no **Create** button.
- **Page**: Combines custom sections on one page, created on each navigation (`PageRoute`). With `publicAccess(true)`, visitors can open it without signing in.

### Nesting Routes Using Subroute
<img width="600px" src="../img/screenshot-subroute-view.png">

## UI Actions

- **GlobalRouteAction**: Buttons placed at the top of a view (e.g., "Add New", "Export").
- **SingleEntityRouteAction**: Actions for the record open in a form, on its page, or in a dialog (e.g., "Start Progress"). Only users who may change the record see them. An action receives the stored record without unsaved changes. `context.updateSelected(TaskRecord.class, task -> task.setStatus("done"))` changes it, saves it, and refreshes the view.
- **MultiEntityRouteAction**: Bulk actions for selected groups of items (see [Bulk Operations](../README.md#bulk-operations--multi-select-actions)).

## UI Components & Factories

- **Dialogs**: `FormDialogFactory`, `ConnectDialogFactory`, `VortexCrudDialogFactory` for consistent modal interactions.
- **Layouts**: `DefaultRouterLayout` provides the standard application shell with navigation.
- **Factories**: `CardFactory` renders entities as cards in List and Kanban views.
- **Search & Filtering**: `GenericFilterableDataProvider` and `SearchField` components enable data exploration.
- **Notifications**: `NotificationPanel` displays user notifications with read/unread status and timestamps.

## Editing Data & Input Types

- **Basic Input**: `TextField`, `TextAreaField`, `PasswordField`, `EmailField`.
- **Numeric**: `IntegerField`, `DoubleField`, `BigDecimalField`.
- **Boolean**: `CheckboxField`.
- **Date & Time**: `DateField`, `DateTimePickerField`.
- **Selection & Relationships**:
  - `SelectField`: Static lists or enum values.
  - `MultiSelectField` / `MultiSelectValueField`: Selecting multiple values or relations.
  - `ReferenceField`: Selecting a single related entity (Many-to-One). `dependsOn` and `matching` limit options to records matching another field of the form (e.g. `.dependsOn(TASK.PROJECT_ID).matching(MILESTONE.PROJECT_ID)` in jOOQ or `@ReferenceField(value = "title", dependsOn = "project", matching = "project")` in JPA). This only affects the form; enforce the rule with a hook or database constraint.
  - `Collection`: Managing One-to-Many or Many-to-Many relationships inline (e.g. subtasks, comments). Long lists scroll and One-to-Many records load lazily. Configured via `Collection` / `CollectionConfiguration` (`form`, `oneToMany` / `manyToMany`, optional `listFactory`).
- **Rich Media & Files**: `ImageField`, `VideoField`, `PdfField`, `FileField`.
- **Rich Content**: `MarkDownField`.
- **System**: `NumericIdField`, `StringIdField`.

## Configuration Models & Lifecycle Hooks

- **DataStoreConfig**: Central configuration mapping a table/repository and its fields to views.
- **IdentityAndAccessManagement (IAM)**: Role-based access control — see [security/README.md](../security/README.md).
- **NotificationPanelConfiguration**: Global notification panel (bell icon). With `userField`, users only see their own notifications. With `messageParametersField`, `messageField` stores an i18n key and the parameter field stores values written with `NotificationParameters.of(...)`.
- **CurrentUser**: Bean exposing the signed-in user's ID for callbacks, such as `.valueProvider(currentUser::id)`.
- **Validators**: Fields accept Vaadin validators via `validators`. With `I18nValidator.maxLength(200)` or `new I18nValidator<>(predicate, "my.key", parameters)`, messages come from the i18n bundle in both forms and APIs (`maxLength` uses `validation.max-length`).
- **Lifecycle Hooks**: Configured via `DataStoreHooks`:

```java
DataStoreHooks<MyRecord> hooks = DataStoreHooks.<MyRecord>builder()
    .beforeCreate(record -> validate(record))
    .afterCreate(record -> sendNotification(record))
    .beforeUpdate(record -> checkPermission(record))
    .build();
```

A `before...` hook rejects the change by throwing `HookValidationException`, e.g. `HookValidationException.ofKey("my.key")`. Forms, dialogs, and lists display the translated message, including for rejected deletions.

## Architecture

### Core Services

- **VortexCrudConfigService**: Provides core access to the application's `VortexCrudConfigurationProvider`.
- **DynamicRouteGenerator**: `VaadinServiceInitListener` that registers dynamic routes at startup.
- **VortexCrudDataStore**: Core CRUD abstraction implemented by [JPA](../jpa/README.md) and [jOOQ](../jooq/README.md), or custom stores.
- **VortexCrudRouteFactory**: Renders a `RouteRenderer` into a Vaadin component.

```mermaid
classDiagram
    class VortexCrudConfigurationProvider
    class VortexCrudConfigService
    class DynamicRouteGenerator
    class RouteRenderer
    class DataStore

    VortexCrudConfigService --> VortexCrudConfigurationProvider: reads the configuration from
    DynamicRouteGenerator --> VortexCrudConfigService: references
    DynamicRouteGenerator --> DynamicRoute: registers as wildcard Vaadin Route
    DynamicRoute --> RouteRenderer: Based on the URL, a RouteRenderer will be resolved and rendered
    RouteRenderer --> DataStore: uses one or more for data access
```

### Type Safety Guarantees

The configuration API is strongly typed, while the generic rendering and binding layer underneath (`Binder<Object>`, reflective field access, dynamic route dispatch) works with erased types. Checks happen at three distinct stages:

- **Compile time**: Route and field builders, datastore wiring, `ApplicationRole` enums, and (with jOOQ) generated table and column references are verified by the Java compiler.
- **Startup**: `FieldValidationStrategy`, `ConfigurationConsistencyValidator`, and `WorkflowDataStore` fail startup if a route or filter names an unknown field, a field's Java/SQL type does not fit its input, a select key or IAM role is undeclared, or a workflow datastore cannot guard conditional updates on its state field. Missing i18n keys cause warnings in the log.
- **Runtime**: Form binding (`DataBinder`), validator invocation, route factory dispatch, and workflow state transitions validate runtime types where erasure applies and fail fast with descriptive `IllegalStateException` messages naming the field, component, or route instead of raw `ClassCastException`s.

### The VortexCrudDataStore Pattern

All writes go through `VortexCrudDataStore`, so hooks and workflows always apply. Reference implementations in core:
- `SignUpView.java` (in `security:core`)
- `FormRouteFactory`
- `FormDialogFactory`

### Relationship Between Routes and Forms

```mermaid
classDiagram
    class Dialog
    class DataStore
    class Field
    class VortexCrudRouteFactory
    class KanbanFactory
    class AppLayout
    class MenuItem
    class FormRouteFactory
    class GridRouteFactory
    class ListRouteFactory
    class MasterDetailRouteFactory
    class SubmenuRouteFactory
    class MultiFormRouteFactory
    class Element
    class Collection

    VortexCrudRouteFactory <|-- GridRouteFactory: implements
    VortexCrudRouteFactory <|-- KanbanFactory: implements
    VortexCrudRouteFactory <|-- ListRouteFactory: implements
    VortexCrudRouteFactory <|-- MasterDetailRouteFactory: implements
    VortexCrudRouteFactory <|-- SubmenuRouteFactory: implements
    VortexCrudRouteFactory <|-- MultiFormRouteFactory: implements
    VortexCrudRouteFactory <|-- FormRouteFactory: implements
    VortexCrudRouteFactory --> AppLayout: contains
    SubmenuRouteFactory --> VortexCrudRouteFactory: contains
    MasterDetailRouteFactory --> VortexCrudRouteFactory: contains
    AppLayout --> MenuItem: contains
    ListRouteFactory --> FormRouteFactory: forwards to
    GridRouteFactory --> FormRouteFactory: forwards to
    FormRouteFactory --> Form: contains
    MultiFormRouteFactory --> FormRouteFactory: contains
    Form --> Element: contains
    Form --> Collection: contains
    VortexCrudRouteFactory --> DataStore: references
    DataStore --> Field: contains
    Element --> Field: references
    Collection --> Field: references
    Collection --> Dialog: creates
    KanbanFactory --> Dialog: creates
    Dialog --> Form: creates
```

### Transactions Across Datastores

Inject `VortexCrudTransactions` into a view or service that needs several datastore writes to commit together. Use `execute` for operations that return a result or `executeWithoutResult` for writes that return nothing. The configured datastores must participate in the same Spring transaction manager. A runtime exception rolls back their writes. Use `afterCommit` inside them for side effects that can't be rolled back, such as sending an email.

Both the [jOOQ](../jooq/README.md) and [JPA](../jpa/README.md) datastores support `updateRecordByIdIfUnchanged`, matching the primary key and expected field value in the same database update. [Ridgeline](../examples/ridgeline/README.md) uses it to update stock and treat unmatched updates as checkout conflicts.

### Concurrent Form Edits

The built-in JPA and jOOQ datastores check the saved record against the state loaded when a form opened. If another save changed it, or if it was deleted, the form keeps the entered values and asks the user to reload before retrying. This applies to edit routes, multi-form routes, and edit dialogs. The comparison and update share a serializable transaction, including datastore hooks and workflows. Custom datastores can implement this behavior through `guardFormUpdate`.

### <a name="state-workflows">State Workflows</a>

Declare a workflow in one place. Each transition can define its checks and actions alongside its source and target states:

```java
var workflow = StateWorkflow.<Status, Task>builder()
        .transition(Status.DRAFT, Status.REVIEW, step -> step.check(this::requireAssignee))
        .transition(Status.REVIEW, Status.DONE, step -> step
                .check(this::requireApproval)
                .action(this::notifyAssignee))
        .transition(Status.REVIEW, Status.DRAFT)
        .build();
```

Bind the workflow to a datastore's state field in the configuration:

- **With jOOQ**: `JooqWorkflowDataStore.of(new JooqDataStore<>(TaskRecord.class, dsl), TASK.STATUS, workflow, transactions)`
- **With JPA**: `JpaWorkflowDataStore.of(new JpaRepositoryDataStore<>(taskRepository, annotations), "status", Task::getStatus, workflow, transactions)`

Pass the resulting store as `dataStoreInstance`. Every update through a form, route action, board, or service then follows the workflow, and Kanban boards on that field only offer allowed columns. A check rejects a change by throwing `HookValidationException`. The write is conditional on the stored state and commits together with the transition's actions. For custom datastores, use `WorkflowDataStore.builder()`. The wrapped datastore must implement `updateRecordByIdIfUnchanged` and return `true` from `supportsConditionalUpdate` for the state field; configuration fails at startup otherwise.

To let users edit transitions at runtime, build the workflow from a table with `DynamicStateWorkflow`. The application registers its checks and actions by key, and each row selects from them. [Relayboard](../examples/relayboard/README.md) uses this for tasks; [Mergeyard](../examples/mergeyard/README.md) declares its pipeline lifecycle in Java.
