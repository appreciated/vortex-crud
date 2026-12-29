# vortex-crud 
<img width="120px" alt="vortex-crud Logo" src="vortex-crud.png"/>

This is a high-level framework built on top of Vaadin Flow, designed to simplify the creation of CRUD applications relying on relationships between data. It uses a declarative configuration approach to define routes, UI components, entities, relationships, and data bindings, reducing the need for manual coding. By providing multiple abstraction layers, `vortex-crud` leverages Vaadin Flow to dynamically generate routes and offers default implementations for UI representation, allowing developers to quickly build and manage CRUD interfaces with minimal effort.

Beyond basic CRUD, the framework makes it easy to interconnect and navigate relational data—linking entities like users with roles or products with categories—and to edit that data through multiple interfaces such as forms, grids, cards, kanban boards, or master–detail views.

Thanks to its **modular** design, `vortex-crud` allows developers to fully customize the user interface using Vaadin components. This provides high flexibility in designing the frontend while still benefiting from the default implementations of `vortex-crud`, which can be extended or replaced as needed.

To keep route configuration lean and type-safe, renderer-specific models such as `GridRoute` and `KanbanRoute` implement the small `RouteRenderer` interface.

## Table of Contents

1. **[Introduction](#introduction)**
   - **[Inspiration](#inspiration)**
   - **[Tech Stack](#tech-stack)**
   - **[Key Features](#key-features)**
2. **[Features in Detail](#supported-routes-inputs)**
   - **[Listing Data](#listing-data)**
      - **[Grid](#grid)**
      - **[Cards](#cards)**
      - **[Kanban](#kanban)**
      - **[Story Map](#story-map)**
      - **[TreeGrid](#treegrid)**
      - **[Calendar](#calendar)**
      - **[Master-Detail](#master-detail)**
      - **[Form](#form)**
      - **[Additional Route Types](#additional-route-types)**
   - **[UI Actions](#ui-actions)**
   - **[Nesting routes using Subroute](#nesting-routes-using-subroute)**
   - **[Editing Data](#editing-data)**
      - **[Input Types](#input-types)**
3. **[Code Examples](#code-examples)**
4. **[Getting Started](#configuration)**
   - **[Terminology](#terminology)**
   - **[Configuration with jOOQ](#configuration-jooq)**
   - **[Configuration with JPA](#configuration-jpa)**
   - **[Security & Authentication](#security--authentication)**
   - **[REST and GraphQL](#rest-graphql)**
      - **[API versions](#api-versions)**
5. **[Database Modeling](#core-concept)**
   - **[Example User-Defined Tables](#data-model-example)**
6. **[Architecture](#architecture)**
   - **[Basic Principles](#basic-principles)**
   - **[Relationship Between Routes and Forms](#relationship-routes-forms)**
   - **[Data Handling](#data-handling)**
   - **[Data Access](#data-access)**
   - **[State workflows](#state-workflows)**
7. **[Roadmap](#roadmap)**
8. **[Contributing](#contributing)**
9. **[Further Development](#further-development)**

# <a name="introduction">Introduction</a>
## <a name="inspiration">Inspiration</a>
`vortex-crud` was inspired by systems like [Directus](https://github.com/directus/directus), which enable user-friendly management of entities and their relationships. However, unlike Directus, which offers a dynamic model, configuration-based solution that requires no code, `vortex-crud` takes a different approach.

Unlike **Directus**, `vortex-crud` relies on static Java code for configuration, providing developers with fine-grained control over data models and underlying logic. This means database schema validation happens directly within the Java code, ensuring the schema stays consistent and aligned with the application. As a result, developers can flexibly extend and reuse the schema, benefiting from a clear and verifiable structure.

The key difference to **Vaadin Flow** is that `vortex-crud` operates at a much higher level of abstraction. While Vaadin is a framework for building UI components, `vortex-crud` simplifies the creation and management of CRUD applications by offering a declarative configuration for routes, UI components, and data bindings. Developers can focus less on manual coding, as the framework automatically handles many tasks, such as generating routes and UI elements based on the defined model. As a side note, Vaadin and `vortex-crud` can both be used at once.

## <a name="tech-stack">Tech Stack</a>
- **Spring Boot**: Making heavy use of dependency injection
- **Vaadin Flow**: Frontend UI components for building interactive applications
- **JPA or jOOQ**: To access your database either use JPA or jOOQ
 
## <a name="key-features">Key Features</a>
- **Declarative definition of Forms and Routes**: Rapidly create complex, user-friendly CRUD applications by describing the application.
- **Modular Architecture**: If the default implementations don't suffice, rely on a fully modular and flexible [architecture](#architecture).
- **Automatic Entity Management**: Let `vortex-crud` handle basic or more complex cases of entity management. For more complicated use cases, provide a custom implementation.
    - **jOOQ Support**
    - **JPA Support**
        - **Database Schema Validation**: Receive notifications if the data model no longer fits your application.
- **i18n Support**
- **Entity Relationship Support**: Manage relationships between entities (Many-to-One, One-to-Many, Many-to-Many).
- **Menu**
- **Appbar**: With app name and icon
- **Nested Hierarchies**
- **Data Filtering**: Filter entity lists in "grid," "list," and "master-detail" routes.
- **Media Support**: Image, video, PDF, and file field types available
- **Multi-Selection Fields**: Support for multi-select with ComboBox and CheckboxGroup variants
- **Custom Action Buttons**: Add custom action buttons to routes for specialized workflows
- **State Workflows**: Declare allowed transitions with their checks and actions once and enforce them on every update
- **Dynamic Fields**: Let users define additional fields at runtime, without a migration
- **Charts**: Opt-in Vega-Lite module
- **Custom Routes**: Add routes not visible in the menu.
- **Lifecycle Hooks**: Intercept operations with before/after hooks for Create, Update, Delete, and Read operations
- **Field Validation**: Use built-in Vaadin validators (email, URL, regex, range, string length) with support for custom validation logic
- **Users and Roles**: Login with a password or OpenID Connect, sign-up and role-based access to routes and fields with the optional security modules
- **REST and GraphQL**: Publish selected data as an API with the same rules as the UI, [API versions](#api-versions), API keys and an OpenAPI document
- **Demo Applications**: Five demo apps that model real products:
  - **Relayboard, project management** (Projects & Subprojects Hierarchy, User Story Map, Task Hierarchy TreeGrid, Dynamic Workflows, Time Tracking, Subtasks, Custom Fields)
  - **Mergeyard, development platform** (GitHub/GitLab-style: Repositories, Issues, PRs, Releases & Assets, Woodpecker CI / Podman Pipelines & Secrets, SSH Keys & Git Server, Wiki, Notifications)
  - **Slotwell, resource planner** (Cal.com-style: Calendar Scheduling, Conflict & Working-Hours Validation, Recurrence, Resource View, Public Booking & Cancellation)
  - **Fader, music library** (Persistent Player, Searchable Catalog, Ordered Playlists, Uploads)
  - **Ridgeline, shop** (Catalog, Product Variants, Cart, Checkout, Limited Stock)

# <a name="supported-routes-inputs">Features in Detail</a>

The main point of this project is, that it decouples rendering from data. 

## <a name="listing-data">Listing Data</a>

`vortex-crud` provides multiple route renderer types for displaying and interacting with your data:

### Grid
Displays data in a card-based grid layout with filtering and navigation.
<img width="600px" src="./img/screenshot-grid-view.png">

### Cards
List view with scrollable card display for browsing entities.
<img width="600px" src="./img/screenshot-card-view.png">

### Kanban
Kanban board with drag-and-drop support and static/dynamic workflow transition rules. Below another record, `parentRouteName` and `parentRouteField` limit a board or list to the records of that parent. With `rowIndexField`, an integer column, users can also order the cards within a column by hand.
<img width="600px" src="./img/screenshot-kanban-view.png">

### Story Map
2D User Story Map matrix crossing horizontal backbone columns (e.g., Milestones/Epics) with vertical release slices (e.g., Sprints), with drag-and-drop and per-cell quick creation.
<img width="600px" src="./img/screenshot-story-map-view.png">

### TreeGrid
Hierarchical tree table for self-referencing entities (e.g., Projects & Subprojects, Tasks & Subtasks / Work Breakdown Structures) with expandable nodes and per-row child creation.
<img width="600px" src="./img/screenshot-tree-grid-view.png">

### Calendar
Interactive calendar view for scheduling date/time-based entities with slot click pre-filling via `FormDialogPayload`. It only loads the entries of the visible period, so an index on the start field pays off. With JPA, the repository also has to extend `JpaSpecificationExecutor`. With JPA on SQLite, add `?date_class=TEXT` to the URL of the database, or Hibernate stores times as numbers.
<img width="600px" src="./img/screenshot-calendar-view.png">

### Master-Detail
Split view with a master list on the left and detail panel on the right.
<img width="600px" src="./img/screenshot-master-detail-view.png">

### Form
Standard form view for creating and editing entities.
<img width="600px" src="./img/screenshot-form-view.png">

### Additional Route Types

- **Form Slide**: Form displayed in a slide-out side panel. This is configured by using a `FormRoute` (or `JooqFormRoute`/`JpaFormRoute`) and setting the dialog factory to `FormSlideFactory`.
- **Single Form**: Allows form routes to function as root routes for editing a specific entity instance by ID (e.g., user profile editing). Configured via `SingleFormRoute` model.
- **Multi-Form**: Handles multiple forms in a single route configuration, enabling complex multi-step or multi-entity editing workflows. Configured via `MultiFormRoute` model, which accepts a list of `FormRoute` instances.
- **Submenu**: Creates nested menu structures for hierarchical navigation, allowing grouping of related routes (configured via `SubmenuRoute` model).
- **Search**: Global search results view, aggregating results from configured routes (configured via `SearchRoute` model)
- **Single Component**: Route displaying a single full-page input component, useful for document editing or specific single-field workflows (configured via `SingleComponentRoute` model)
- **Custom**: Enables the integration of fully custom Vaadin components/views into the routing system (configured via `CustomRoute` model)
  - Use `CustomViewFactoryRoute` as the detail page of a list. Set its `form` to the form for new records, otherwise the list has no **Create** button
- **Page**: Combines custom sections on one page, created on each navigation (configured via `PageRoute` model). With `publicAccess(true)`, visitors can open it without signing in

## <a name="ui-actions">UI Actions</a>
A flexible action system to add interactivity to views:

- **GlobalRouteAction**: Buttons placed at the top of a view (e.g., "Add New", "Export").
- **SingleEntityRouteAction**: Actions for the record that is open in a form, on its page or in a dialog (e.g., "Start Progress"). Only users who may change the record see them. An action receives the stored record, without changes that aren't saved yet. `context.updateSelected(TaskRecord.class, task -> task.setStatus("done"))` changes it, saves it and refreshes the view.
- **MultiEntityRouteAction**: Bulk actions for selected groups of items. The built-in list routes don't support selection yet, so these actions stay disabled there (see [Bulk Operations](#bulk-operations--multi-select-actions)).

## <a name="ui-components">UI Components & Factories</a>
Reusable building blocks for a consistent user interface:

- **Dialogs**: `FormDialogFactory`, `ConnectDialogFactory`, `VortexCrudDialogFactory` for consistent modal interactions.
- **Layouts**: `DefaultRouterLayout` provides the standard application shell with navigation.
- **Factories**: `CardFactory` renders entities as cards in List and Kanban views.
- **Search & Filtering**: `GenericFilterableDataProvider` and `SearchField` components enable data exploration.
- **Notifications**: `NotificationPanel` component displays user notifications, supporting read/unread status and timestamps.

## <a name="nesting-routes-using-subroute">Nesting routes using Subroute</a>
<img width="600px" src="./img/screenshot-subroute-view.png">

## <a name="editing-data">Editing Data</a>

### Input Types
A rich set of fields for data input and display, handling various data types and relationships:

- **Basic Input**: `TextField`, `TextAreaField`, `PasswordField`, `EmailField`.
- **Numeric**: `IntegerField`, `DoubleField`, `BigDecimalField`.
- **Boolean**: `CheckboxField`.
- **Date & Time**: `DateField`, `DateTimePickerField`.
- **Selection & Relationships**:
    - `SelectField`: For static lists or Enum values.
    - `MultiSelectField` / `MultiSelectValueField`: For selecting multiple values or relations.
    - `ReferenceField`: For selecting a single related entity (Many-to-One).
        - `dependsOn` and `matching` limit the selection to records that fit another field of the form. With `.dependsOn(TASK.PROJECT_ID).matching(MILESTONE.PROJECT_ID)`, or `@ReferenceField(value = "title", dependsOn = "project", matching = "project")` with JPA, a task only offers the milestones of its project. This only affects the form; enforce the rule with a hook or a constraint.
    - `Collection`: For managing One-to-Many or Many-to-Many relationships inline (e.g. subtasks, comments).
        - Long lists scroll. One-to-Many records are loaded while scrolling.
        - Configured via `CollectionConfiguration` (or `Collection` model).
        - **Key Properties**:
            - `form`: Defines the `FormRoute` used to edit the child items.
            - `oneToMany` / `manyToMany`: Defines the relationship type and target.
            - `listFactory`: Custom factory for listing items (optional).
- **Rich Media & Files**:
    - `ImageField`: For uploading and displaying images.
    - `VideoField`: For uploading and playing videos.
    - `PdfField`: For uploading and viewing PDF documents.
    - `FileField`: For generic file upload and download.
- **Rich Content**: `MarkDownField` for rich text editing.
- **System**: `NumericIdField`, `StringIdField` for handling entity identifiers.

## <a name="configuration-models">Configuration & Data Models</a>
Models that define the application's structure and behavior:

- **DataStoreConfig**: The central configuration for mapping data to views.
- **IdentityAndAccessManagement (IAM)**: Configuration for Role-Based Access Control (RBAC), defining Roles and permissions.
- **NotificationPanelConfiguration**: Configuration for the global notification panel (bell icon), including message sources, timestamps, and read status management. With `userField`, users only see their own notifications. With `messageParametersField`, `messageField` contains an i18n key and the other field its values, written with `NotificationParameters.of(...)`, so everybody reads notifications in their own language.
- **CurrentUser**: Bean with the ID of the signed-in user for callbacks, such as `.valueProvider(currentUser::id)` for a "my tasks" page or a hook that sets the author.
- **Validators**: A field takes Vaadin validators through `validators`. With `I18nValidator.maxLength(200)` or `new I18nValidator<>(predicate, "my.key", parameters)`, the message comes from the i18n bundle, in forms and in the APIs. `maxLength` needs the text `validation.max-length`, for example `At most {0} characters`.
- **Relationships**: Configuration support for OneToMany and ManyToMany relationships.

### Lifecycle Hooks
`vortex-crud` supports lifecycle hooks to intercept data operations. These are configured using the `DataStoreHooks` builder:

```java
DataStoreHooks<MyRecord> hooks = DataStoreHooks.<MyRecord>builder()
    .beforeCreate(record -> validate(record))
    .afterCreate(record -> sendNotification(record))
    .beforeUpdate(record -> checkPermission(record))
    .build();
```

A `before...` hook rejects the change by throwing a `HookValidationException`, for example `HookValidationException.ofKey("my.key")`. Forms, dialogs and lists then show its text, also when it rejects a deletion.

# <a name="code-examples">Code Examples</a>

The repository includes several example applications located in the `examples/` directory to help you get started and understand different aspects of the framework.

## Feature Showcases
Comprehensive examples demonstrating all available field types, route renderers, and configuration options.

- **[jOOQ SQLite Example](examples/jooq-sqlite-example)** (`examples/jooq-sqlite-example`)
  The primary reference implementation for jOOQ integration. It provides a complete overview of the framework's capabilities, including:
  - **All Field Types**: From basic text/numbers to rich media (Image, Video, PDF) and collections.
  - **All Route Types**: Grid, List, Kanban, Master-Detail, Calendar, Form Slide, Submenus, and Custom routes.
  - **Advanced Features**: Many-to-Many relationships, Security (RBAC, Login/Signup), and Custom DataStores.

- **[JPA SQLite Example](examples/jpa-sqlite-example)** (`examples/jpa-sqlite-example`)
  The counterpart to the jOOQ example, demonstrating the same comprehensive feature set using JPA. It highlights:
  - **Annotation-Based Configuration**: Defining field types directly on Entity classes.
  - **JPA Repositories**: Using Spring Data JPA repositories as DataStores.
  - **Entity Relationships**: Handling JPA associations in the UI.

## Domain-Specific Demos
The [demo overview](examples/DEMO_OVERVIEW.md) links to the screenshots, explains which features each app exercises and lists the remaining use cases to test.

- **[Vega-Lite charts](charts/vega-lite)** are available as an opt-in framework module. Mergeyard and Slotwell render responsive charts from their configured data stores.

- **[Ridgeline shopping demo](examples/ridgeline)** covers catalog filtering, product variants, a persisted cart, conditional checkout steps, competing orders for limited stock, a board on which staff prepare the orders, and product and stock management.

- **[Fader music demo](examples/fader)** combines a persistent audio player with a searchable catalog, ordered playlists, likes, listening history and uploads. Its `PageRoute` sections are created on each navigation.

  [![Fader music library](img/screenshot-fader.png)](examples/fader)

- **[Relayboard project management demo](examples/relayboard)** (`examples/relayboard`)
  A project management tool featuring Projects, Tasks, Milestones, and Labels. It demonstrates a **Custom Field System** where users can dynamically define new fields for entities, stored as JSON.
  - **Key Features**: Time Tracking, Subtasks, Comments, Attachments, and complex Role-Based Access Control using strategies. Task status changes follow a **state workflow** that users can edit at runtime. Forms, action buttons and Kanban boards share it.

- **[Mergeyard developer platform demo](examples/mergeyard)** (`examples/mergeyard`)
  A platform similar to GitHub/GitLab, managing Repositories, Issues, Pull Requests, and Organizations. Like the Project Management demo, it utilizes the custom field system for extensibility.
  - **Key Features**: Dashboard with analytics, Wiki/Git integration, Star/Watch repositories, and a Notification system.

- **[Slotwell resource planner demo](examples/slotwell)** (`examples/slotwell`)
  An application for scheduling appointments and managing resources.
  - **Key Features**:
    - **Public booking links** let guests book available times without a staff account.
    - **Customer Management**: Dedicated entity and view for customers.
    - **Recurring Appointments**: Support for repeating events.
    - **Resource View**: A Master-Detail view for browsing Rooms and managing their appointments.
    - **Resource Board**: A Kanban board grouping appointments by Room.
    - **Availability checks** run through data store hooks before saving.

## <a name="configuration">Getting Started</a>
`vortex-crud` currently supports only Java-based configuration to define routes and data stores. Below is a smaller example of how to configure a part of a project management application using jOOQ and JPA.

### <a name="terminology">Terminology</a>
- **Data Store**: An abstraction layer (similar to a Spring Repository or DAO) that manages data for a single database table.
    - **Field**: Represents a database column as a child component of the data store.
- **Route**: Defines navigational paths and display configurations (e.g., grids, lists, or Kanban boards). Routes are linked to specific data stores to fetch and display data.
    - **Form**: A specialized type of route that includes elements for creating or editing data. It can interact with one or multiple data stores, depending on the elements it contains.
        - **Element**: A UI field within the form, serving as a child component that binds to a specific field in the data store.

### <a name="configuration-jooq">vortex-crud with jOOQ</a>
Here is a brief example of how to use the jOOQ integration with `vortex-crud`. For a more comprehensive example, refer to `examples/jooq-sqlite-example`.

```java
@Service
public class ExampleJooqConfiguration implements VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public ExampleJooqConfiguration(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        // Configure accessible data and its editable fields for vortex-crud
        var projectsConfig = JooqDataStoreConfig.of(PROJECTS)
                .dataStoreInstance(new JooqDataStore<>(PROJECTS.getRecordType(), dsl))
                .fields(Map.of(
                        PROJECTS.ID, JooqNumericIdField.builder().build(),
                        PROJECTS.NAME, JooqTextField.builder().build(),
                        PROJECTS.DESCRIPTION, JooqTextAreaField.builder().build()
                ))
                .build();

        // Define a reusable form. It edits the entities of the route it is attached to
        var projectForm = JooqFormRoute.builder()
                .titleField(PROJECTS.NAME)
                .fields(List.of(
                        JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").build()
                        // ...
                ))
                .build();

        // Configure a grid route for displaying and navigating PROJECTS entries
        Map<String, RouteRenderer<?, ?, ?>> routes = Map.of(
                "projects-cards", JooqGridRoute.builder()
                        .defaultRoute(true)
                        .dataStoreConfig(projectsConfig)
                        .iconFactory(FACTORY::create)
                        .title("route.projects.title-cards")
                        .itemFactory(new CardFactory())
                        .titleField(PROJECTS.NAME)
                        .descriptionField(PROJECTS.DESCRIPTION)
                        .writeRoles(List.of("manager", "admin"))
                        .form(projectForm)
                        .build()
                // ...
        );

        // Build the vortex-crud application using defined routes and datastores
        return JooqApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("some_i18n")
                .routes(routes)
                .build();
    }
}
```

### <a name="configuration-jpa">vortex-crud with JPA</a>
Below is another brief example of how to use the JPA integration with `vortex-crud`. A more detailed example can be found under `examples/jpa-sqlite-example`.

#### Key Difference: JPA uses Annotation-Based Field Configuration

Unlike jOOQ (which uses manual field configuration), **JPA field types are defined using annotations directly on entity fields**. This provides a cleaner, more declarative approach that keeps field metadata close to the entity definition.

#### Available JPA Field Annotations

**Basic Text Fields:**
- `@TextField` - Single-line text input
- `@EmailField` - Email validation + text input
- `@PasswordField` - Password input with masking
- `@TextAreaField` - Multi-line text input

**Numeric Fields:**
- `@IntegerNumberField` - Integer numbers
- `@DoubleNumberField` - Decimal numbers
- `@BigDecimalNumberField` - High-precision decimal numbers

**Date/Time Fields:**
- `@DateField` - Date picker
- `@DateTimePickerField` - Date and time picker

**Selection Fields:**
- `@CheckboxField` - Boolean input
- `@SelectField` - Dropdown selection
- `@ReferenceField` - Foreign key reference to another entity

**Media Fields:**
- `@ImageField` - Image upload and display
- `@VideoField` - Video handling
- `@PdfField` - PDF file upload and handling
- `@FileField` - General file upload and handling

**Rich Text and Identifiers:**
- `@MarkDownField` - Markdown editor
- `@NumericIdField` / `@StringIdField` - Entity identifiers

**Multi-Selection Fields:**
- `@MultiSelectField` - Multi-selection with ComboBox or CheckboxGroup
- `@MultiSelectValueField` - Multi-select for enums and string values

#### JPA Entity Example with Annotations

```java
@Entity
public class Project {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @IntegerNumberField
    private Integer id;

    @TextField
    private String name;

    @TextAreaField
    private String description;

    @DateField
    private LocalDate endDate;

    @ReferenceField
    @ManyToOne
    private User owner;
}
```

#### JPA Configuration Example

```java
@Service
public class ExampleJpaConfiguration implements VortexCrudConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final ProjectRepository projectRepository;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;
    private final JpaFieldService fieldService;

    public ExampleJpaConfiguration(ProjectRepository projectRepository,
                                   JpaFieldAnnotationRegistryService annotationRegistryService,
                                   JpaFieldService fieldService) {
        this.projectRepository = projectRepository;
        this.annotationRegistryService = annotationRegistryService;
        this.fieldService = fieldService;
    }

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        var projectStore = new JpaRepositoryDataStore<>(projectRepository, annotationRegistryService);
        var projectsConfig = JpaDataStoreConfig.builder(projectRepository, projectStore)
                .withServices(fieldService, Map.of(projectStore.getModelClass(), projectStore))
                .build();

        var projectForm = JpaFormRoute.builder()
                .titleField("name")
                .fields(List.of(
                        JpaFormElement.builder("name", "route.projects.labels.name").build(),
                        JpaFormElement.builder("description", "route.projects.labels.description").build(),
                        JpaFormElement.builder("endDate", "route.projects.labels.end_date").build()
                        // Fields are automatically detected from entity annotations
                ))
                .build();

        Map<String, RouteRenderer<?, ?, ?>> routes = Map.of(
                "projects-cards", JpaGridRoute.builder()
                        .defaultRoute(true)
                        .dataStoreConfig(projectsConfig)
                        .iconFactory(FACTORY::create)
                        .title("route.projects.title-cards")
                        .itemFactory(new CardFactory())
                        .titleField("name")
                        .descriptionField("description")
                        .writeRoles(List.of("manager", "admin"))
                        .form(projectForm)
                        .build()
                // ...
        );

        return JpaApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("some_i18n")
                .routes(routes)
                .build();
    }
}
```

**Note:** Field types are automatically detected from the annotations on your JPA entities - no need to manually configure them in the DataStoreConfig.

## Security & Authentication

`vortex-crud` includes a security module for user management and authentication. The implementation uses `vortex-crud`'s own data access patterns rather than traditional Spring Security approaches.

### Configuration Example

Configure authentication and user management in your application configuration. You can define granular permissions for routes and fields.

```java
.identityAndAccessManagement(
    LocalIdentityAndAccessManagement.builder()
        .dataStoreConfig(userDataStoreConfig) // Assuming user data store config is created
        .availableRoles(Roles.builder().roles(List.of("user", "manager", "admin", "guest")).build())
        .defaultReadRoles(List.of("user")) // Default roles required to read data
        .defaultWriteRoles(List.of("admin")) // Default roles required to write data
        .signUpEnabled(true)
        .signUpRole("user") // Optional. Without it, new users have no role and have to be approved first
        .loginView(LoginView.class)
        .signUpView(SignUpView.class)
        .username(JpaFormElement.builder("username", "labels.username").build())
        .password(JpaFormElement.builder("passwordHash", "labels.password").build())
        .signUpFields(List.of(
            JpaFormElement.builder("firstName", "labels.firstName")
                .readOnlyForRoles(List.of("guest")) // Field-level permission
                .build(),
            JpaFormElement.builder("lastName", "labels.lastName").build()
        ))
        .build()
)
```

### Role enums and contextual roles

Use an enum that implements `ApplicationRole` for names checked by the Java compiler. The SQLite examples use this pattern:

```java
import com.github.appreciated.vortex_crud.core.config.model.ApplicationRole;

enum AppRole implements ApplicationRole {
    ADMIN, MANAGER, VIEWER
}
```

Pass `ApplicationRole.roles(AppRole.ADMIN, AppRole.MANAGER)` to `writeRoles` or any other role-list builder. Use `AppRole.VIEWER.roleName()` for `signUpRole`. By default, the enum names become lowercase strings such as `admin`. Existing string configuration and stored role names use the same format.

When IAM is enabled, declare global roles with `availableRoles(Roles.builder().roles(...).build())`. Add `.contextualRoles(List.of("owner"))` to that builder for names your role resolver returns for a particular record, such as a project's owner. Startup checks role references. Sign-up and a form element's `readOnlyForRoles` require global roles.

### <a name="disable-users">Disable Users</a>

Administrators can lock out a user who misbehaves or whose account was compromised. Name a boolean column of the user table and add it to the user form:

```java
LocalIdentityAndAccessManagement.builder()
    .disabledField(USERS.DISABLED)
```

A disabled user can't sign in anymore, neither with a password nor with OpenID Connect, and the APIs reject their password and keys. Sessions that are already open end with the next request, including buttons on open pages. Nothing is deleted, so enabling the user again also makes the old password and keys work again, even stolen ones. After an attack, delete the keys and set a new password first. [Mergeyard](examples/mergeyard/README.md) asks the administrator about it with a `formLogic` on the user form.

### Passwords in Forms

The column named in `.password(...)` is hashed whenever a form saves it, so administrators can set passwords in the user form and users can change theirs in a profile. The form never shows the stored hash, and an empty field keeps the current password. Code that writes to the datastore itself has to hash the password with the `PasswordEncoder` bean.

### Sign in with OpenID Connect

With the module `security:oidc`, users sign in at a provider such as Keycloak, Entra ID, Okta or Authentik instead of with a local password:

```kotlin
implementation(project(":security:oidc"))
```

```properties
spring.security.oauth2.client.registration.keycloak.client-id=my-app
spring.security.oauth2.client.registration.keycloak.client-secret=...
spring.security.oauth2.client.registration.keycloak.scope=openid,profile,email
spring.security.oauth2.client.provider.keycloak.issuer-uri=https://login.example.com/realms/my-realm

vortex-crud.oidc.registration=keycloak
# Default: roles
vortex-crud.oidc.roles-claim=realm_access.roles
# Default: preferred_username
vortex-crud.oidc.username-claim=preferred_username
```

The user table stays, because permissions and other records refer to it. Name the columns for the permanent ID at the provider, the roles and the time of the last sign-in, how long the API can be used after a sign-in, and the claims for further fields:

```java
LocalIdentityAndAccessManagement.builder()
    .externalLogin(new ExternalLogin<>(USERS.EXTERNAL_ID, USERS.EXTERNAL_ROLES, USERS.LAST_SIGN_IN_AT, Duration.ofDays(30), Map.of(
        USERS.FIRST_NAME, "given_name",
        USERS.LAST_NAME, "family_name")))
```

- **Users** are created at their first sign-in and then found by the permanent ID, even if their name changes at the provider. If the username already belongs to a local user, the sign-in is rejected. To connect existing users, fill in their ID column.
- **Roles** come from the provider at every sign-in, in addition to roles in the user table. They must have the names in `availableRoles`; others are ignored. Without any role, the sign-in is rejected. The provider has to put them into the ID token or the user info, which Keycloak doesn't do by default.
- **Login and sign-up pages** of the framework are turned off, and logging out also ends the session at the provider.
- **API clients** still need an API key. They have the roles of the last sign-in. Once it is older than the configured time, the API rejects them until the user signs in again, so the access of people who leave ends by itself. To end it at once, [disable the user](#disable-users).

[Mergeyard](examples/mergeyard/README.md#sign-in-with-keycloak) has a complete example with Keycloak.

For any other login, such as SAML or LDAP, declare your own `SecurityFilterChain` bean named `securityFilterChain`. It replaces the login of the framework. Set `externalLogin(...)` as well and create the local users with their roles and the time of the last sign-in yourself. Many SAML and LDAP directories can also be connected through Keycloak.

### Granular Permissions
`vortex-crud` supports fine-grained access control:
- **Route Level**: Use `.writeRoles(...)` and `.readOnlyRoles(...)` on any route configuration (e.g., `GridRoute`, `FormRoute`) to restrict access. A page in a submenu needs access to both the submenu and the page. Users without write access don't see create, save, delete or link buttons and can't move cards. A form without its own roles uses those of the route that opens it. The menu and submenus only show pages the user may open.
- **Field Level**: Use `.readOnlyForRoles(...)` on form elements (like `JpaFormElement` or `JooqFormElement`) to make specific fields read-only for certain user roles, or `.readOnly(true)` to make them read-only for everyone.
- **Form Level**: Use `.readOnly(true)` on a `FormRoute`, `MultiFormRoute` or `SingleFormRoute` to only show the record. Nobody can create, change or delete records there, including those in its lists. Use `.isDeleteButtonHidden(true)` on a `FormRoute` or `MultiFormRoute` if records can be changed but not deleted. This only affects the form: published API resources have their own settings, and a datastore hook can enforce a rule everywhere. If this depends on the record, use `.editableWhen(...)` on a `FormRoute`, such as `.editableWhen(comment -> Objects.equals(comment.get(COMMENT.AUTHOR_ID), currentUser.id()))`. The other records are only shown.
- **Record Level**: Pass a condition to the datastore. It becomes part of the `WHERE` of every query, so that a user can only read, update and delete the matching records, in every route, search, selection and API that uses this datastore:

```java
new JooqDataStore<>(PROJECTS.getRecordType(), dsl, new DataStoreHooks<>(),
        () -> PROJECTS.OWNER_ID.eq(currentUserId()))
```

With JPA, the condition is a `Specification`, and the repository also has to extend `JpaSpecificationExecutor<Project>`:

```java
new JpaRepositoryDataStore<>(projectRepository, annotationRegistryService, new DataStoreHooks<>(),
        (project, query, builder) -> builder.equal(project.get("ownerId"), currentUserId()))
```

The condition is evaluated for every query. Your own queries and the linked records of a many-to-many list don't use it, and background tasks need their own datastore without it. [Mergeyard](examples/mergeyard) hides private repositories and everything in them this way.

### User Entity Example

```java
@Entity
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @EmailField
    private String username;

    @PasswordField
    private String passwordHash;

    @TextField
    private String firstName;

    @TextField
    private String lastName;

    @ManyToMany
    private Set<Role> roles;

    // getters and setters...
}
```

### Key Architectural Note

`vortex-crud` uses its own `VortexCrudDataStore` abstraction for user management. **Do not** create traditional Spring Security components like `UserDetailsService` or custom repository methods. The framework handles data access through its own patterns - see `SignUpView.java` in the security module for a reference implementation.

## <a name="rest-graphql">REST and GraphQL</a>

An application can offer its data to other programs. Add one or both modules and publish **resources**. Nothing is available without being listed:

```kotlin
implementation(project(":api:rest"))
implementation(project(":api:graphql"))
```

```java
JooqApplication.builder()
    .apiResources(Map.of(
        "projects", JooqApiResource.builder()
            .dataStoreConfig(projectsConfig)
            .fields(List.of(
                ApiResourceField.of(PROJECTS.NAME, "name"),
                ApiResourceField.of(PROJECTS.TAGS_MULTI, "tags"),
                ApiResourceField.readOnly(PROJECTS.UPDATED_AT, "updatedAt")))
            .operations(Set.of(ApiOperation.CREATE, ApiOperation.UPDATE))
            .writeRoles(List.of("admin", "manager"))
            .build()))
```

- **Fields** have a public name, so a column can be renamed without breaking clients. Passwords and custom field types can't be published.
- **Operations** are read-only unless listed. An update only changes the fields that are sent.
- **Rules**: roles, required fields, validators and hooks apply as in the UI. So does a workflow on the [datastore](#state-workflows), but not a workflow that is only set on a Kanban route. Record filters (`filters`) limit which records can be read and written.
- **With JPA**, use `JpaApiResource` and property names instead of columns.

| | REST | GraphQL |
| --- | --- | --- |
| **Address** | `/api/rest/projects`, `/api/rest/projects/1` | `POST /api/graphql` |
| **Read** | `GET`, with `page`, `size` (up to 200) and `filter.name=Alpha` | `projects(page, size, filter)`, `projectsById(id)` |
| **Write** | `POST`, `PATCH`, `DELETE` | `createProjects`, `updateProjects`, `deleteProjects` |
| **Errors** | Status code and problem details, with invalid fields in `errors` | `extensions.code` and `extensions.fields` |

```bash
curl -H "Authorization: Bearer demo-key-max" "http://localhost:8080/api/rest/projects?size=2"
```

Clients only sign in with an API key. It identifies its owner and has the same roles. Usernames with passwords are not accepted, so that an application never has to store a password and each key can be revoked on its own. Use HTTPS in production. Configure the table that holds the keys; without it, an application with published resources does not start. Only hashes are stored:

```java
LocalIdentityAndAccessManagement.builder()
    .apiKeys(new ApiKeys<>(userApiKeyConfig,
        USER_API_KEY.USER_ID, USER_API_KEY.KEY_HASH, USER_API_KEY.TITLE, USER_API_KEY.CREATED_AT))
```

`ApiKeysView` lets users create and delete their own keys. A new key is only shown once:

```java
routes.put("api-keys", PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
    .title("api-keys.title")
    .section((context, query) -> new ApiKeysView<>(context))
    .build());
```

`ApiKey.create(...)` creates a key from code.

A session of the UI is not accepted. The modules bring the security module with them, and the application does not start without user management and a user store such as `:security:userstore-local`, so published resources are never open to everyone.

The REST module describes its resources as an [OpenAPI](https://www.openapis.org) document at `/api/rest/openapi.json`, for example to generate clients. It describes the version named in the `Api-Version` header. It needs a sign-in as well and lists the published resources and fields for every user, also those a role has no access to.

GraphQL clients find their schema at `/api/graphql/schema.graphqls`.

### <a name="api-versions">API versions</a>

The published resources always describe the newest version of the API. Declare every change that would break existing clients, similar to a Liquibase changelog. The requests and responses of older clients are then converted for REST and GraphQL:

```java
.apiVersions(ApiVersions.startingWith("2026-12-01")
    .version("2027-01-15", changes -> changes
        .renameField("tasks", "assignee", "assignedTo"))
    .version("2027-03-01", changes -> changes
        .removeField("projects", "budget", ApiFieldType.DECIMAL, project -> null)
        .requireField("tasks", "priority", "MEDIUM")))
```

- **Clients** name their version in the `Api-Version` header. Without it they get the oldest version, so a new version doesn't break them.
- **New optional fields** need no entry.
- **To end support** for the oldest version, remove its `startingWith` and start with the next one. Clients that still name the old version get an error.
- **Other changes**, such as splitting a resource, need a second resource like `projects-v2` on the same datastore.

**Recommended: test your API against regressions.** The API follows from the configuration, so an edit that looks harmless can break clients. Generate the OpenAPI document of every version, commit it, and compare it with the running application in a test:

```java
ApiContract.verifyJson(Path.of("src/test/api/2026-12-01/openapi.json"), openApiOfTheRunningApplication);
```

`ApiContract` is part of `ui-test-base`. The test fails as soon as a document differs. If existing clients would break, declare the change. Then run the tests with `UPDATE_API_CONTRACT=true` and review the diff. After a declared change, the documents of older versions should stay the same, apart from new optional fields and filters on removed fields. Also test important requests against the application, because the documents don't cover roles, hooks and validators. See `AbstractApiTest` and the [SQLite example](examples/jooq-sqlite-example/src/test/api).

Operations that span several tables, such as placing an order, remain endpoints of the application.

# <a name="core-concept">Database Modeling</a>
`vortex-crud` does not impose its own database model. Instead, users define their own data model, and `vortex-crud` integrates seamlessly with it. The JPA implementation of `vortex-crud` ensures that the view representation is consistent with the provided model. If you use the local user management, you also need tables for users and roles. Their names and columns are up to you:

```sql
-- User management (examples)
CREATE TABLE users (...);
CREATE TABLE roles (...);
CREATE TABLE user_roles (...);
```

## <a name="data-model-example">Example User-Defined Tables</a>
Users can define custom tables as needed, such as `projects`, `tasks`, and `task_comments`:

```sql
CREATE TABLE projects (...);
CREATE TABLE tasks (...);
CREATE TABLE task_comments (...);
```

# <a name="roadmap">Roadmap</a>

## 🧱 Foundation Hardening

Before growing the feature surface further, the existing core needs to earn the "solid foundation" claim. These items take priority over new features.

### Smaller Demo Configurations
**Impact**: Medium | **Effort**: Medium | **Priority**: Low

Some demos describe the whole application in one class, up to 1,500 lines in Mergeyard. Split them into pieces that are easy to read, such as one per area with its datastores, forms and routes.

### Scoped Sidebar Navigation (Mergeyard)
**Impact**: Medium | **Effort**: Medium

Unlike the other demos where the left-hand menu is global, Mergeyard's sidebar menu should always reflect the current context:
- Scope the left navigation entries to the currently selected project (repository) or project group (organization)
- Update the sidebar items dynamically when switching between a project, a project group, and the top-level overview
- Provide framework support for context-scoped navigation so other multi-project/multi-tenant apps can use the same pattern

**Value**: Matches how GitLab/GitHub-style workspaces navigate within a project or group instead of repeating global links.

### Scalable Data Paths
**Impact**: High | **Effort**: Medium

Current hot paths cap out early (JSON-stored dynamic field values cannot be filtered or sorted):
- Query strategy for dynamic fields (JSON functions where the DB supports them, optional index/shadow columns)
- Cache dynamic workflow/field definitions per request instead of querying per interaction
- Define and document an honest scale envelope (target: 10k+ entities per board/grid)

**Value**: "Internal Jira" means years of accumulated tasks. The data paths must survive that.

### First-Class Escape Hatches
**Impact**: High | **Effort**: Medium

Every real internal tool needs at least one thing the framework doesn't provide. Today that means dropping to raw Vaadin in a `CustomRoute` or `PageRoute` and losing form binding and field-level permissions:
- Document `FormLogic` as stable, supported API with examples (auto-calculation, dynamic filtering)
- Stable typed accessors for form components (no `instanceof` against internal wrapper types)
- Helpers so `CustomRoute`/`CustomViewFactoryRoute` views can reuse data stores, permission checks, i18n, and navigation
- Cookbook: "when you outgrow the declarative model" — the supported path from config to custom code

**Value**: The escape hatch decides whether users stay on the framework or fork away from it.

### Schema Evolution & Migration Workflow
**Impact**: High | **Effort**: High

Change is the hardest part of the current model: every schema change requires a hand-written Liquibase changeset, a jOOQ regeneration, and a matching configuration update — three artifacts that must stay in sync manually. This is the biggest source of friction for humans and the biggest failure mode for LLM agents:
- Config-first migration drafting: diff the declared configuration/entities against the actual schema and generate Liquibase changeset drafts for review
- One-command change workflow: apply changeset → regenerate jOOQ classes → surface the config locations that need updating
- Extend startup schema validation (today JPA-only via Hibernate `validate`) to the jOOQ side with actionable mismatch errors
- Lean on dynamic fields and `DynamicStateWorkflow` for the volatile parts of a domain — they exist precisely so that day-to-day change needs **no** migration; reserve real migrations for structural changes
- Migration linting: catch destructive changes (dropped columns with data, type narrowing) before they run

**Value**: A framework for evolving internal tools is judged by the cost of change, not the cost of the first version.

## 🎯 High Priority Features

### Bulk Operations & Multi-Select Actions
**Impact**: High | **Effort**: Medium

The most requested feature for production CRUD applications:
- Multi-select checkboxes in Grid/List views
- Batch actions (delete, update fields, assign categories, etc.)
- Declarative bulk action configuration
- Confirmation dialogs for destructive operations
- Progress indicators for long-running bulk operations

**Value**: Every production application needs this. Enables efficient data management workflows.

### Export Features
**Impact**: High | **Effort**: Medium

Essential for business applications:
- Export current view to CSV, Excel, PDF
- Respect active filters and sorting
- Custom column selection
- Template-based PDF reports
- Scheduled exports
- Email export results

**Value**: Critical business requirement. Enables reporting and data sharing.

### Advanced Filter Builder UI
**Impact**: High | **Effort**: Medium

Power user feature for complex data queries:
- Visual filter builder with AND/OR conditions
- Field-specific operators (contains, starts with, between, in, etc.)
- Save and load filter presets
- Shareable filter URLs
- Quick filters for common queries
- Filter templates

### Declarative Charts
**Impact**: Medium | **Effort**: Medium

The opt-in [Vega-Lite module](charts/vega-lite/README.md) renders charts from specifications that application code fills with data. Still open:
- Bind charts to configured data stores instead of passing rows by hand
- Aggregate in the database rather than loading all rows into memory
- Reusable chart templates for common cases

**Value**: Applications get charts from configuration instead of writing queries and specifications for each one.

### Inline Grid Editing
**Impact**: Medium | **Effort**: Medium

Planned support for editing fields directly in a grid:
- Double-click cell to edit in place
- Field-specific inline editors
- Client-side and server-side validation
- Batch save changes
- Keyboard navigation (Tab, Enter, Escape)
- Undo/redo support

**Value**: Reduces friction for common editing tasks. Expected in modern applications.

### Comments Component
**Impact**: Medium | **Effort**: Medium

A dedicated comments component for records instead of modeling comments as a generic child list:
- Chronological or threaded comment stream bound to a child datastore
- Author avatar/name, relative timestamps, and optional Markdown rendering
- Inline compose box with role-based edit and delete permissions
- Optional mentions and integration with the notification panel

**Value**: Common collaboration pattern for issues, tasks, reviews, and approvals without custom UI code.

### Labels / Tags Component
**Impact**: Medium | **Effort**: Low

A dedicated labels and tags component for categorizing records:
- Colored pill/badge rendering in grids, lists, Kanban cards, and forms
- Searchable multi-select picker with color swatches and optional inline label creation
- Works with both many-to-many label tables and multi-value fields
- Clickable label filtering in collection views

**Value**: Replaces plain text multi-selects with compact, scannable categorization across views.

## 🚀 New Route Types

### TreeGrid Enhancements
**Impact**: Medium | **Effort**: Medium

`TreeGridRoute` already shows hierarchical data with expandable nodes and per-row child creation. Still open:
- Drag-and-drop reordering and moving nodes to another parent
- Inline node editing
- Breadcrumb navigation

### Responsive Dashboard Grid
**Impact**: Medium | **Effort**: Low

Dashboards differ too much between applications for a route type of their own. They stay custom pages, and the [Vega-Lite module](charts/vega-lite/README.md) supplies the layout. Mergeyard and Slotwell already use its responsive CSS grid for metrics and charts. Still open:
- Rename the styles, which are still called `demo-dashboard`, and document them as supported API

### Report Route
**Impact**: Medium | **Effort**: Medium

Dedicated reporting interface:
- Parameter-based report generation
- Template-based layouts
- Export to multiple formats
- Scheduled report generation
- Report history and versioning

## 🔧 Enhanced Features

### Import Features
**Impact**: High | **Effort**: High

Complement to export functionality:
- Bulk import from CSV, Excel, JSON
- Field mapping UI
- Validation and error reporting
- Preview before commit
- Conflict resolution strategies
- Import templates

### Enhanced Validation
- **Cross-field validation**: Validate relationships between fields
- **Async validation**: Server-side uniqueness checks, external API validation
- **Conditional validation**: Rules that change based on other field values
- **Field dependency chains**: Automatically validate dependent fields

### Additional Field Types
- **TimeField**: Time-only picker (without date)
- **DurationField**: Time period input (hours, minutes, seconds)
- **CurrencyField**: Monetary values with currency symbols
- **PhoneField**: Phone number validation and formatting
- **URLField**: URL validation with link preview
- **ColorField**: Color picker for theme/branding
- **JSONField**: Raw JSON editing with syntax highlighting
- **CodeField**: Code editor with syntax highlighting
- **RatingField**: Star ratings, thumbs up/down
- **SliderField**: Numeric range selection

### Collection Editing Enhancements
- **Spreadsheet-style editing**: Excel-like interface for collections
- **Drag-and-drop reordering**: Visual reordering of collection items
- **Bulk collection operations**: Add/remove/update multiple items at once
- **Collection filtering**: Filter items within collections
- **Collection sorting**: Custom sort orders

## 🔐 Security & Authentication

### Enhanced Authentication Options
- API access with the tokens and roles of an [OpenID Connect provider](#sign-in-with-openid-connect)
- SAML 2.0 and LDAP modules
- Multi-factor authentication (MFA)

### Advanced Authorization
- **Permission inheritance**: Hierarchical role structures
- **Field-level permissions**: Hide fields based on roles (`readOnlyForRoles` already makes them read-only)
- **Dynamic permissions**: Rules evaluated at runtime
- **Audit trail**: Track who accessed/modified what data

## 🔌 API & Integration

### Resource Layer
**Impact**: Medium | **Effort**: Medium

REST and GraphQL share the [published resources](#rest-graphql), and the planned MCP server will use them too. Still open:
- Let forms and resources use the same rules for required fields and validators instead of defining them twice
- Resolve the permissions of a user once per request instead of once per field, if it turns out to be too slow
- Sorting, and filters other than "equals"

### REST and GraphQL Enhancements
**Impact**: Medium | **Effort**: High

- Sign-in with tokens of an OpenID Connect provider (JWT) next to API keys
- Expiry dates and restricted rights for API keys
- Rate limiting and throttling
- Changes of field types between [API versions](#api-versions)
- CORS configuration
- Follow references between resources in one GraphQL query
- Real-time subscriptions

### MCP Server for AI Agents
**Impact**: High | **Effort**: Medium

Let agents work with an application through the [Model Context Protocol](https://modelcontextprotocol.io), as an opt-in module. The configuration already describes the fields, validators, roles and workflows, so applications should not have to write tools by hand:
- Generate search, read, create, update and delete tools from the published resources, read-only by default
- Derive tool schemas from the resource fields, including select values, required fields and references
- Offer the allowed workflow transitions of a record as tools and return check failures as structured errors
- Let applications register their own tools for business operations such as placing an order
- Act on behalf of an authenticated user and record agent writes in the audit log

It builds on the [published resources](#rest-graphql), because an MCP client bypasses the UI and its checks.

**Value**: Every `vortex-crud` application becomes usable by agents through configuration alone, under the same rules as its users.

### WebMCP Support
**Impact**: Medium | **Effort**: Medium

[WebMCP](https://github.com/webmachinelearning/webmcp) lets a page offer tools to an agent in the user's browser, within the user's existing session:
- Register tools for the current route, such as filtering a list, filling a form or running a route action
- Reuse the tool definitions of the MCP module and remove tools when the user navigates away
- Leave the final save to the user by default

**Status**: The API is experimental in Chrome and still changing. Start with a small prototype behind a flag, and build the MCP server first.

### Message Bus Integration
**Impact**: High | **Effort**: High

Connect applications with other systems through a message broker such as Kafka or RabbitMQ, as opt-in modules:
- Publish an event when a record is created, changed or deleted, or when a workflow changes its state, chosen in the configuration of the datastore
- Describe the content of an event with the fields of the [published resources](#rest-graphql), so that internal columns stay internal and [API versions](#api-versions) apply to events too
- Save each event in the same transaction as the change and send it afterwards (outbox), so that none gets lost and none is sent for a change that was rolled back
- Receive messages and write them through the datastore, so that hooks, validation and workflows apply, and ignore messages that arrive twice
- Update open pages of other users, also when the application runs on several servers

**Value**: Other systems react to changes at once instead of asking the API again and again.

### Webhook Support
**Impact**: Medium | **Effort**: Medium

Trigger external systems on entity changes, based on the same events as the [message bus](#message-bus-integration):
- Configurable webhook endpoints
- Event filtering (create, update, delete)
- Retry logic
- Signature verification
- Webhook testing tools

## 📊 Advanced Features

### Entity Versioning
**Status**: Planned

Track complete entity history:
- Automatic version snapshots on changes
- Version comparison UI
- Rollback to previous versions
- Version metadata (timestamp, user, comment)

### Full Audit Logging
**Status**: Planned

Comprehensive change tracking:
- Who changed what and when
- Before/after value comparison
- Audit log UI for administrators
- Configurable retention policies
- Export audit logs

### Soft Delete
**Status**: Planned

Recoverable deletion:
- Mark records as deleted instead of removing
- Trash/restore functionality
- Auto-purge after retention period
- Filter to show/hide deleted records

### Prefiltered Routes
**Status**: Partly implemented

List, grid, Kanban, calendar, story map, tree grid and master-detail routes accept `filters(...)` with static and dynamic values, which new records created there also start with. Still open:
- Count badges for filtered views

## ⚡ Performance & Optimization

### Query Optimization
- **N+1 detection**: Automatic detection and warnings
- **Eager/lazy loading**: Configurable fetch strategies
- **Query result caching**: Configurable cache layers
- **Database index recommendations**: Suggest indexes for filter, search and order fields. The [performance tests](#performance-tests) already report references without an index
- **Pagination optimization**: Efficient large dataset handling

### Smaller Browser Bundle
**Impact**: Medium | **Effort**: High

Vaadin normally ships only the components that its scanner finds in the routes. It can't see the dynamic routes of Vortex CRUD, so applications have to set `optimizeBundle = false` and deliver every component to the browser, which slows down the first visit. Find another solution, such as deriving the used components from the configuration at build time.

### Lazy Loading UI
- Lazy-loaded form sections (tabs, accordions)
- Virtual scrolling for large lists
- Progressive image loading
- Code splitting for routes

## 🎨 UI/UX Improvements

### Theme System
- Comprehensive theming support
- White-labeling capabilities
- Custom CSS variable sets
- Theme preview/switcher (the app layout can already switch between light and dark)

### Responsive Design
- Mobile-optimized layouts
- Tablet-specific views
- Touch-friendly controls
- Responsive form layouts
- Mobile navigation patterns

### Accessibility
- WCAG 2.1 AA compliance
- Screen reader optimization
- Keyboard navigation
- High contrast themes
- Focus management

## 📖 Developer Experience

### Simplified Configuration DSL
- Shorthand methods for common patterns
- Sensible defaults to minimize configuration
- Configuration templates (user management, blog, e-commerce)
- Fluent API improvements
- Complete the `Jooq*`/`Jpa*` syntactic-sugar layer so the three type parameters only surface where they add safety — the generics themselves are a deliberate design decision (they are what makes the configuration type-safe) and will not be removed

### Enhanced Documentation
- Interactive tutorials
- Video walkthroughs
- Architecture decision records (ADRs)
- Live examples in documentation
- Configuration cookbook

### Developer Tools
- Clear error messages with fix suggestions
- Performance monitoring dashboard
- Debug mode with detailed logging
- Configuration diff tool

## 🎁 Starter Templates

Production-ready application templates:
- **Blog/CMS**: Content management with categories, tags, comments
- **E-commerce Admin**: Products, orders, inventory management
- **User Management System**: Organizations, teams, permissions
- **Project Management**: Tasks, milestones, time tracking
- **CRM**: Contacts, leads, opportunities, activities
- **Help Desk**: Tickets, SLA tracking, knowledge base

## 📝 Other Enhancements

### Custom Repository Support
Allow custom data sources beyond databases:
- File system access
- External API integration
- In-memory data stores
- Hybrid data sources

### Notifications
- Email notifications
- Push notifications
- Notification preferences per user
- Notification templates

# <a name="architecture">Architecture</a>
The architecture of `vortex-crud` is modular and declarative, designed to streamline CRUD application development with minimal coding effort. Built on Vaadin Flow, it automatically generates routes and manages entities and their relationships using jOOQ or JPA.

A collection of central registries acts as the core for generating Vaadin components, including routes, forms, and data stores, all based on configuration metadata. This approach ensures flexibility, scalability, and seamless integration while allowing for easy customization of data handling, UI rendering, and complex entity management.

While the `core` module handles the UI implementations and the generation of routes, the data store implementations are separated into the `jooq` and `jpa` modules for better modularity.

## <a name="core-services">Core Services</a>
The framework is powered by several core services:

- **Dynamic Routing**: `DynamicRouteGenerator` automatically builds and registers Vaadin routes based on your configuration.
- **Data Store Abstraction**: `VortexCrudDataStore` provides a unified API for data access, including complex filtering, sorting, and pagination, allowing the core UI to be backend-agnostic.
- **Security**: `VortexCrudRbacPermissionChecker` ensures users only access routes and actions permitted by their roles.
- **Internationalization**: `TranslationService` manages localization across the application.
- **File Management**: `LocalFileResourceProvider` and its variants for images, PDFs and videos store and serve files. Implement `VortexCrudResourceProvider` for other storage.
- **Context**: `VortexCrudContext` aggregates application services and provides execution context to stateless UI factories.

## Basic Principles
At its core, `vortex-crud` relies on dependency injection, with the `VortexCrudConfigurationProvider` as the entry point. You implement it and return the configuration of your application. Core services read this configuration through `VortexCrudConfigService`. Based on it, the `DynamicRouteGenerator` automatically registers the necessary routes.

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

## <a name="data-handling">Data Handling and Management</a>

The demos use PostgreSQL, and the two SQLite examples run without a database server. All writes go through `VortexCrudDataStore`, so that hooks and workflows apply. With JPA, Hibernate can check at startup that the entities match the schema. With jOOQ, the classes are generated from the schema. Custom `DataStore` implementations are also supported, requiring only the implementation of the relevant interface.

An application doesn't start if its configuration contains a mistake that would break a page later:

- a route, filter or datastore names a field that its table or entity doesn't have, or a form shows a field that isn't configured in the datastore
- the type of a field doesn't fit its input, such as a `DateField` on a text column
- a select names unknown options, or `signUpRole` an unknown role

Missing texts cause warnings in the log. Undeclared role references fail startup when IAM is enabled.

### Type Safety Guarantees

The configuration API is strongly typed, while the generic rendering and binding layer underneath (`Binder<Object>`, reflective field access, dynamic route dispatch) works with erased types. Checks happen at three distinct stages:

- **Compile time**: Route and field builders, datastore wiring, `ApplicationRole` enums, and (with jOOQ) generated table and column references are verified by the Java compiler.
- **Startup**: `FieldValidationStrategy`, `ConfigurationConsistencyValidator`, and `WorkflowDataStore` fail startup if a route or filter names an unknown field, a field's Java/SQL type does not fit its input, a select key or IAM role is undeclared, or a workflow datastore cannot guard conditional updates on its state field.
- **Runtime**: Form binding (`DataBinder`), validator invocation, route factory dispatch, and workflow state transitions validate runtime types where erasure applies and fail fast with descriptive `IllegalStateException` messages naming the field, component, or route instead of raw `ClassCastException`s.

### The VortexCrudDataStore Pattern

**Important:** `vortex-crud` uses its own data access abstraction instead of traditional Spring patterns. This is a core architectural decision that differentiates it from vanilla Spring Boot applications.

#### Reference Implementations

To understand how to work with `VortexCrudDataStore`, examine these existing implementations:
- **`SignUpView.java`** - Shows how to create and save user entities with password hashing
- **`FormRouteFactory`** - Demonstrates form-based entity editing
- **`FormDialogFactory`** - Shows dialog-based entity creation/editing

#### Why This Pattern?

This abstraction allows `vortex-crud` to:
- Support both JPA and jOOQ with the same configuration API
- Generate UI components dynamically from metadata
- Maintain a clean separation between UI and data access

The following diagram provides a simplified view of the architecture, illustrating the relationships between different components. Note that factories (like `CardFactory`) are instantiated directly in the configuration and passed to the route definitions, providing a clear and type-safe way to define UI behavior.

## <a name="relationship-routes-forms">Relationship Between Route Renderers and Forms</a>

**Note:** All route factories implement the `VortexCrudRouteFactory` interface. Routes are defined using the `RouteRenderer` configuration model.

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

## <a name="data-access">Data Access</a>

The following provides a simplified overview of how data renderers access data. As with other components, classes are not instantiated directly; instead, they are created based on the types specified in the configuration.

**Note:** All route factories implement `VortexCrudRouteFactory` and use `VortexCrudDataStore` for data access.

```mermaid
classDiagram
    class VortexCrudRouteFactory
    class FormRouteFactory
    class GridRouteFactory
    class KanbanFactory
    class ListRouteFactory
    class MasterDetailRouteFactory
    class SubmenuRouteFactory
    class MultiFormRouteFactory
    class DataStore

    VortexCrudRouteFactory <|-- GridRouteFactory: implements
    VortexCrudRouteFactory <|-- KanbanFactory: implements
    VortexCrudRouteFactory <|-- ListRouteFactory: implements
    VortexCrudRouteFactory <|-- MasterDetailRouteFactory: implements
    VortexCrudRouteFactory <|-- SubmenuRouteFactory: implements
    VortexCrudRouteFactory <|-- MultiFormRouteFactory: implements
    VortexCrudRouteFactory <|-- FormRouteFactory: implements
    SubmenuRouteFactory --> VortexCrudRouteFactory: contains
    MasterDetailRouteFactory --> VortexCrudRouteFactory: contains
    ListRouteFactory --> DataStore: uses
    GridRouteFactory --> DataStore: uses
    FormRouteFactory --> DataStore: uses
    KanbanFactory --> DataStore: uses
    MasterDetailRouteFactory --> DataStore: uses
    MultiFormRouteFactory --> FormRouteFactory: contains
```

### Transactions across datastores

Inject `VortexCrudTransactions` into a view that needs several datastore writes to commit together. Use `execute` for operations that return a result or `executeWithoutResult` for writes that return nothing. The configured datastores must participate in the same Spring transaction manager. A runtime exception rolls back their writes. Use `afterCommit` inside them for things that can't be rolled back, such as sending an email.

Both the jOOQ and JPA datastores also support `updateRecordByIdIfUnchanged`. It matches the primary key and expected field value in the same database update. Ridgeline uses it to update stock and treats an unmatched update as a checkout conflict. Its database schema also prevents negative stock. See the [shopping demo](examples/ridgeline/README.md).

### Concurrent form edits

The built-in JPA and jOOQ datastores check the saved record against the state loaded when a form opened. If another save changed it, or if it was deleted, the form keeps the entered values and asks the user to reload before retrying. This applies to edit routes, multi-form routes, and edit dialogs. The comparison and update share a serializable transaction, including datastore hooks and workflows. Custom datastores can implement this behavior through `guardFormUpdate`.

### State workflows

Declare a workflow in one place. Each transition can define its checks and actions alongside its source and target states.

```java
var workflow = StateWorkflow.<Status, Task>builder()
        .transition(Status.DRAFT, Status.REVIEW, step -> step.check(this::requireAssignee))
        .transition(Status.REVIEW, Status.DONE, step -> step
                .check(this::requireApproval)
                .action(this::notifyAssignee))
        .transition(Status.REVIEW, Status.DRAFT)
        .build();
```

Bind the workflow to a datastore's state field in the configuration. With jOOQ:

```java
var taskStore = JooqWorkflowDataStore.of(new JooqDataStore<>(TaskRecord.class, dsl),
        TASK.STATUS, workflow, transactions);
```

With JPA:

```java
var taskStore = JpaWorkflowDataStore.of(new JpaRepositoryDataStore<>(taskRepository, annotations),
        "status", Task::getStatus, workflow, transactions);
```

Pass `taskStore` as the `dataStoreInstance`. Every update through a form, route action, board or service then follows the workflow, and Kanban boards on that field only offer allowed columns. A check rejects a change by throwing `HookValidationException`. The write is conditional on the stored state and commits together with the transition's actions. For custom datastores, use `WorkflowDataStore.builder()`. The wrapped datastore must implement `updateRecordByIdIfUnchanged` and return true from `supportsConditionalUpdate` for the state field; configuration fails at startup otherwise.

To let users edit transitions at runtime, build the workflow from a table with `DynamicStateWorkflow`. The application registers its checks and actions by key, and each row selects from them. [Relayboard](examples/relayboard/README.md) uses this for tasks. Mergeyard declares its pipeline lifecycle in Java.

# <a name="contributing">Contributing</a>
`vortex-crud` is open-source and welcomes contributions! If you’d like to contribute, open an issue and let's discuss.

# <a name="further-development">Setup a development environment</a>

To get started with development

1. **Clone the repository**
2. **Install Java 21, and Podman or Docker.** The Gradle wrapper downloads Gradle, and the build runs Liquibase and the jOOQ code generation. For the demos, it starts PostgreSQL in the container `vortex-crud-postgres` on port 54320. To use your own server, set `POSTGRES_HOST`, for example to `localhost:5432`. It needs the user `postgres` with the password `postgres` and the databases `mergeyard`, `relayboard`, `slotwell`, `fader` and `ridgeline`. The two SQLite examples need no server
3. **Run the jOOQ example application** from the repository root and open [http://localhost:8080](http://localhost:8080):

   ```bash
   sh ./gradlew :examples:jooq-sqlite-example:bootRun
   ```

   On Windows, use `gradlew.bat`. To start it from your IDE, run `com.github.appreciated.vortex_crud.example.jooq.Application` with `examples/jooq-sqlite-example` as the working directory.
4. **Run all checks** with `sh ./gradlew check`. Add `-PrunUiTests=false` to skip the browser tests.

## <a name="ui-testing">UI Testing</a>
The project includes a shared test module `ui-test-base` which provides a robust infrastructure for UI verification using **Playwright**. This module contains abstract test classes (e.g., `AbstractGridTest`, `AbstractKanbanTest`) that can be extended to test your specific implementations, ensuring that your `vortex-crud` application works as expected across different backend implementations (JPA/jOOQ).

The tests of the framework and of the two SQLite examples use SQLite, those of the demos PostgreSQL. The datastores of both backends are tested with both, see [AGENTS.md](AGENTS.md#tests).

## <a name="performance-tests">Performance tests</a>
The module `performance-test` starts the packaged examples, reads from their configuration which pages, API resources and datastores they have, and measures all of them. OpenTelemetry traces show which SQL statements each one leads to.

```bash
sh ./gradlew :performance-test:fader                      # One example
sh ./gradlew :performance-test:performanceTest            # All of them, takes about 80 minutes
sh ./gradlew :performance-test:fader -Psizes=50,1000      # With other database sizes in MB
```

Each example is measured with a database of 100, 250 and 500 MB, made from copies of its sample data. A calendar shows about 200 entries per week at every size. The reports in `performance-test/build/reports/performance` compare the times and list everything that looks wrong: cases that get slower with more data, repeated and slow statements, references without an index, errors, and memory that a page keeps after the user left it. For pages with many images, that memory is overstated by up to about 50 KB per visit, because the test remembers the address of every image. The packaged application doesn't.

With JPA, set `spring.jpa.properties.hibernate.default_batch_fetch_size=50`, otherwise lists send one query per record for each relation. The tests aren't part of `check`.

For more detailed information on the project structure, modules, and testing infrastructure, please refer to [DEV_README.md](DEV_README.md).
