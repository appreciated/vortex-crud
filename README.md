# Vortex Forge

[![Build](https://github.com/appreciated/vortex-forge/actions/workflows/gradle.yml/badge.svg?branch=main)](https://github.com/appreciated/vortex-forge/actions/workflows/gradle.yml) [![Security](https://github.com/appreciated/vortex-forge/actions/workflows/security.yml/badge.svg?branch=main)](https://github.com/appreciated/vortex-forge/actions/workflows/security.yml)

<img width="120px" alt="Vortex Forge logo" src="vortex-forge.png"/>

Vortex Forge simplifies editing relational data. It is a declarative framework for **Spring Boot** and **Vaadin Flow** with equal support for **JPA** and **jOOQ**, from simple forms to boards, calendars, workflows and APIs. Describe your datastores, routes, forms, workflows, and permissions in Java. It validates the configuration at startup, renders the UI, and publishes REST & GraphQL APIs under the same rules.

| Kanban & Workflows | Forms & Relations |
| --- | --- |
| <img width="420" alt="Kanban board view" src="img/screenshot-kanban-view.png"/> | <img width="420" alt="Form view" src="img/screenshot-form-view.png"/> |
| **Story Map** | **Calendar** |
| <img width="420" alt="Story map view" src="img/screenshot-story-map-view.png"/> | <img width="420" alt="Calendar view" src="img/screenshot-calendar-view.png"/> |
| **Filterable Grids & Export** | **Settings Route** |
| <img width="420" alt="Grid view with filters and export" src="img/screenshot-grid-view.png"/> | <img width="420" alt="Settings route" src="img/screenshot-settings-view.png"/> |
| **Filters with Counts** | **Master-Detail** |
| <img width="420" alt="List with a filter by status and the number of records for each value" src="img/screenshot-filter-view.png"/> | <img width="420" alt="Master-detail view" src="img/screenshot-master-detail-view.png"/> |
| **Global Search** | **Custom Guest Pages** |
| <img width="420" alt="Search panel with customers and appointments" src="img/screenshot-search.png"/> | <img width="420" alt="Public booking page with free times" src="img/screenshot-booking.png"/> |
| **Notifications** | **Page with All Notifications** |
| <img width="420" alt="Unread notifications below the bell in the header" src="img/screenshot-notifications.png"/> | <img width="420" alt="All notifications of the user" src="img/screenshot-relayboard-notifications.png"/> |

## How It Works in Java

You keep full Java control and your own database schema. Define one `VortexConfigurationProvider` bean and wire your datastores, routes, and optional API resources.

### Example with jOOQ

```java
var taskStore = JooqWorkflowDataStore.of(
        new JooqDataStore<>(TASKS.getRecordType(), dsl),
        TASKS.STATUS, taskWorkflow, transactions);

var tasksConfig = JooqDataStoreConfig.typed(TASKS)
        .dataStoreInstance(taskStore)
        .field(TASKS.ID, JooqNumericIdField.builder().build())
        .field(TASKS.TITLE, JooqTextField.builder().required(true).build())
        .field(TASKS.STATUS, JooqSelectField.builder().values("task-status").build())
        .build();

var taskForm = JooqFormRoute.forTable(TASKS)
        .titleField(TASKS.TITLE)
        .field(TASKS.TITLE, "tasks.title")
        .field(TASKS.STATUS, "tasks.status")
        .editableWhen(task -> !"DONE".equals(task.getStatus()))
        .build();

return JooqApplication.builder()
        .applicationName("app.name")
        .routes(Map.of(
                "tasks", JooqKanbanRoute.forTable(TASKS)
                        .defaultRoute(true)
                        .dataStoreConfig(tasksConfig)
                        .title("tasks.board")
                        .titleField(TASKS.TITLE)
                        .columnField(TASKS.STATUS)
                        .writeRoles(ApplicationRole.roles(AppRole.ADMIN, AppRole.EDITOR))
                        .form(taskForm)
                        .build()))
        .apiResources(Map.of(
                "tasks", JooqApiResource.builder()
                        .dataStoreConfig(tasksConfig.config())
                        .fields(List.of(
                                ApiResourceField.of(TASKS.TITLE, "title"),
                                ApiResourceField.of(TASKS.STATUS, "status")))
                        .operations(Set.of(ApiOperation.CREATE, ApiOperation.UPDATE))
                        .build()))
        .build();
```

### Example with JPA

With JPA, field types live as annotations on your `@Entity` class and are discovered automatically:

```java
@Entity
public class Task {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @NumericIdField
    private Integer id;

    @TextField private String title;
    @SelectField(values = "task-status") private String status;
}
```

```java
var taskStore = JpaWorkflowDataStore.of(
        new JpaRepositoryDataStore<>(taskRepository, annotations),
        "status", Task::getStatus, taskWorkflow, transactions);

var tasksConfig = JpaDataStoreConfig.builder(taskRepository, taskStore)
        .withServices(fieldService, Map.of(Task.class, taskStore))
        .build();
```

## What You Get Out of the Box

- **Declarative UI, custom Vaadin whenever needed**: Grids, card lists, Kanban boards, Story Maps, TreeGrids, Calendars, Master-Detail, forms with field sections, multi-forms, slide panels, scoped sidebars, submenus, and search. Mix in custom Vaadin views via `CustomRoute`, `CustomViewFactoryRoute`, or `PageRoute`.
- **Equal JPA & jOOQ backends**: Both implement `VortexDataStore` with lifecycle hooks, multi-store transactions, lost-update protection on forms, atomic conditional updates, record-level visibility (`visibleRecords`), separate tenants in one database (`JooqTenantDataStore`, `JpaTenantDataStore`), and state workflows.
- **Fail-fast configuration**: Compile-time builders and `ApplicationRole` enums, startup checks for unknown fields, field/input type mismatches, undeclared roles/selects, and workflow stores, plus descriptive runtime errors.
- **History & trash**: An audit log records who changed what, with old and new values, and forms show the history of a record. Deleted records can go to a trash, from which users restore them.
- **Security & APIs**: Optional local user store, OpenID Connect (Keycloak, Entra ID, Okta, Authentik), granular route/field/form/record permissions, plus REST and GraphQL publishing with API keys, OpenAPI, and API versioning.
- **Extensible**: JSON-backed dynamic fields, runtime-editable state workflows, database BLOB storage (`DataStoreResourceProvider`), opt-in Vega-Lite charts, shared Playwright UI tests, and OpenTelemetry performance benchmarks.

## Modules & Documentation

| Module | What it covers | Docs |
| --- | --- | --- |
| **`core`** | Routes, inputs, UI actions & components, hooks, transactions, concurrent edits, workflows, architecture & type safety | [core/README.md](core/README.md) |
| **`jooq`** | jOOQ datastore, codegen setup, conditional updates, workflows, `LowerCaseEnumConverter` | [jooq/README.md](jooq/README.md) |
| **`jpa`** | Spring Data JPA datastore, entity field annotations, conditional updates, workflows, Hibernate tips | [jpa/README.md](jpa/README.md) |
| **`security`** | `security:core`, `security:userstore-local`, `security:oidc`: IAM, role enums, OIDC/Keycloak, permissions | [security/README.md](security/README.md) |
| **`api`** | `api:rest` and `api:graphql`: resource publishing, API keys, OpenAPI, GraphQL schema, API versioning | [api/README.md](api/README.md) |
| **`charts:vega-lite`** | Opt-in Vega-Lite charts and dashboard layouts | [charts/vega-lite/README.md](charts/vega-lite/README.md) |
| **`test`** | Helpers for the tests of your application: browser tests, own database, API contracts, missing texts | [test/README.md](test/README.md) |
| **`performance-test`** | Automated 100 to 500 MB database benchmarks and SQL trace analysis | [performance-test/README.md](performance-test/README.md) |

For common tasks, see the [configuration cookbook](docs/COOKBOOK.md). For repository layout and contributor guidelines, see [DEV_README.md](DEV_README.md), and for the reasons behind the design the [decision records](docs/adr/README.md).

## Examples & Demos

See [examples/DEMO_OVERVIEW.md](examples/DEMO_OVERVIEW.md) for screenshots and feature coverage across all apps.

| [Mergeyard](examples/mergeyard/README.md) (Git platform) | [Fader](examples/fader/README.md) (Music library) |
| --- | --- |
| <img width="420" alt="Mergeyard dashboard" src="img/screenshot-mergeyard-dashboard.png"/> | <img width="420" alt="Fader music library" src="img/screenshot-fader.png"/> |

- **SQLite feature showcases** (no database server needed): [jOOQ SQLite Example](examples/jooq-sqlite-example) · [JPA SQLite Example](examples/jpa-sqlite-example)
- **PostgreSQL domain demos**:
  - [Relayboard](examples/relayboard/README.md): Project management (Story Map, TreeGrid, dynamic workflows, custom fields, time tracking)
  - [Mergeyard](examples/mergeyard/README.md): GitHub/GitLab-style platform (repositories, issues, PRs, scoped sidebar navigation, Git/SSH, pipelines, REST/GraphQL, Keycloak)
  - [Slotwell](examples/slotwell/README.md): Resource & appointment planner (calendar, conflict validation, recurrence, public booking, multi-tenancy, REST/GraphQL)
  - [Fader](examples/fader/README.md): Music library (persistent audio player, searchable catalog, ordered playlists, uploads)
  - [Ridgeline](examples/ridgeline/README.md): Shop (catalog, variants, cart, checkout with conditional stock updates, staff board)

## Quick Start

Requires **Java 25** (and Podman or Docker for the PostgreSQL demos; the SQLite examples need no server).

```bash
# Run a SQLite showcase (http://localhost:8080)
sh ./gradlew :examples:jooq-sqlite-example:bootRun
# or
sh ./gradlew :examples:jpa-sqlite-example:bootRun

# Run all checks including Playwright browser tests
sh ./gradlew check
# Without browser tests
sh ./gradlew check -PrunUiTests=false
```

On Windows, use `gradlew.bat`. For PostgreSQL demos, Gradle starts container `vortex-forge-postgres` on port `54320` (or set `POSTGRES_HOST` to use your own server).

## Using the Released Jars

Every tag `vX.Y.Z` publishes the library modules as version `X.Y.Z` to [GitHub Packages](https://github.com/appreciated/vortex-forge/packages) and attaches the jars to the GitHub release. GitHub Packages requires a token with `read:packages`, even for public packages:

```kotlin
repositories {
    mavenCentral()
    maven {
        url = uri("https://maven.pkg.github.com/appreciated/vortex-forge")
        credentials {
            username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
            password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
        }
    }
}

dependencies {
    implementation("com.github.appreciated.vortex-forge:vortex-forge-jooq:X.Y.Z") // or vortex-forge-jpa
    implementation("com.github.appreciated.vortex-forge.security:vortex-forge-security-userstore-local:X.Y.Z")
}
```

Published artifacts: `vortex-forge-core`, `-jpa`, `-jooq`, `-api-rest`, `-api-graphql`, `-charts-vega-lite`, `-test` (group `com.github.appreciated.vortex-forge`) and `vortex-forge-security-core`, `-security-userstore-local`, `-security-oidc` (group `com.github.appreciated.vortex-forge.security`).

To release, describe the version in [CHANGELOG.md](CHANGELOG.md) and push a tag: `git tag v1.0.0 && git push origin v1.0.0`. The workflow runs the checks first and publishes only if they pass.

## Escape Hatches

Generated forms and routes can be extended without dropping out of the framework:

- **`FormLogic` & `FormFields`**: Attach `FormLogic.typed((binder, fields, entity, context) -> ...)` to any `FormRoute` for type-safe component lookups (`fields.get(FIELD, DateTimePicker.class)`), change listeners (`fields.onChange(...)`), and visibility/read-only toggles. Type mismatches fail fast with a descriptive `IllegalStateException`.
- **`CustomViewSupport` & `ContextualCustomViewFactory`**: Custom pages (`CustomRoute` and `CustomViewFactoryRoute`) can use `contextualViewFactory((record, support) -> ...)` or `context.viewSupport(route)` to reuse the route's datastore, permission checks (`canWrite`), i18n translations (`text`), transactions (`runInTransaction`), and navigation.
- **Built-in List & Collection Power Features**: `ListRoute` supports multi-select bulk actions (`MultiEntityRouteAction` with confirmation dialogs and `executeBatch`), opt-in inline grid editing with undo (`inlineEditable(true)`), paginated CSV/JSON export & mapped import (`exportEnabled(true)`, `importEnabled(true)`), Vaadin `Avatar` table columns (`.avatar(true)`, `.avatarOnly(true)`, `.avatarImageField(...)` on `FormElement`), count badges (`showCountBadge(true)`), and filters that users add step by step, with an input that suits each field, the number of records for each value, and links that can be shared (`filterBuilderEnabled(true)`). Collections support dedicated chronological comment streams (`CommentsCollectionFactory`) and colored chip pickers (`ChipCollectionFactory`).
- **Partial Adoption & Embedding**: Scope all generated CRUD routes and internal links under an optional URL prefix via `Application.basePath("admin")`, or embed generated forms and grids directly inside existing tabs, dialogs, or custom `@Route` views via `VortexEmbed.form(...)` and `VortexEmbed.grid(...)`.
- **Docked Side Forms & Contextual Form Column**: Use `FormSlideFactory.docked()` on any route or collection to dock the form beside the entire application while the window is at least `800px` plus the dock width wide (`1220px` by default), and to show a modal `Dialog` below that. Set another breakpoint with `FormSlideFactory.docked("420px", 1000)`. Configure `FormRoute.contextFields(...)` to add a responsive right-hand contextual column beside the main form (for metadata like status, assignee, labels, or a comments/chat stream), sharing the same binder, validators, and permissions.
- **Phones & Tablets**: All route types adapt to small screens: forms use one column, dialogs fit the screen, and the global search becomes an icon.
- **Rich Text**: `MarkDownField` renders a HugeRTE editor. Load your own plugins with `externalPlugins(Map.of("my_plugin", "/VAADIN/editor/my-plugin.js"))` and set built-in plugins, toolbar or raw options with `editorCustomizer`. Slotwell adds a menu with the placeholders of its email templates this way.
- **Settings, Help Texts, Validation & Field Types**: Configure categorized Android Preference-style screens with `SettingsRoute` (title + summary rows, instant-save or explicit save, per-item roles, and nested sub-screens with their title and a way back), form banners (`FormRoute.helpText`), native field helper texts (`FormElement.helperText`), cross-field/conditional/uniqueness validators (`FormValidator`), drag-and-drop reparenting in `TreeGridRoute`, and additional field types (`SwitchField`, `TimeField`, `DurationField`, `CurrencyField`, `PhoneField`, `UrlField`, `ColorField`, `CodeField` including `CodeField.json()`, `RatingField`, `SliderField`).
- **Scale & Performance**: See [performance-test/README.md](performance-test/README.md) for the verified scale envelope (100/250/500 MB benchmarks, 10k+ records per grid/board, `JsonRouteFilter`, and per-request caching).

## Background

The original idea was inspired by [Directus](https://directus.io), which builds an admin interface and APIs on top of an existing SQL database. Vortex Forge applies this to Java, with the configuration in code. If you prefer visual tools and a larger ecosystem, look at [Jmix](https://www.jmix.io), which is also based on Spring Boot and Vaadin.

## Roadmap & Contributing

Planned work (including scheduled reports, template-based PDF reports, MCP/event integrations, versioning, and audit logging) is tracked in [ROADMAP.md](ROADMAP.md).

Contributions are welcome. Open an issue to discuss ideas or changes.
