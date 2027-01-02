# Guide for AI agents

Vortex Forge is a framework on Spring Boot and Vaadin Flow that simplifies editing relational data. Applications describe routes, forms, tables, workflows and permissions in Java, and the framework renders the UI and serves the APIs. **It has its own patterns and is not a vanilla Spring Boot application.**

This file is the only guide for agents; `CLAUDE.md` just imports it. For features and configuration see [README.md](README.md), for the developer introduction [DEV_README.md](DEV_README.md), for recipes [docs/COOKBOOK.md](docs/COOKBOOK.md), and for the reasons behind the design [docs/adr](docs/adr/README.md).

## DO NOT:
- Create custom repository methods
- Create `@Service` classes for data access
- Use `@Transactional` for CRUD operations
- Create custom implementations like `UserDetailsService`

## DO:
- **Write through `VortexDataStore`, always.** Hooks and workflows are enforced there.
- Read through `VortexDataStore` in core and for simple lookups. Custom pages and dashboards may read with jOOQ or JPA directly when they need joins, sorting, search or aggregates. Direct reads skip datastore read hooks, so the page applies its own access rules. Never load a whole table to filter or sort it in Java.
- Never read a related record per row. Load those of a whole page with `getRecordsByIds`; `ReferenceLabels.load` does it for references.
- Do not add a general query API to core. Extend the datastore only when a core route needs it.
- Look at existing implementations: `FormRouteFactory`, `FormDialogFactory`, `SignUpView`
- **Use `RouteRenderer.dataStoreInstance()` or `DataStoreConfig.dataStoreInstance()` to get DataStores**
- Use `ReflectionService` for field access in generic framework code. Demo views with typed records can use generated accessors and continue to persist through `VortexDataStore`.
- Use `VortexTransactions` when writes to multiple configured datastores need to commit or roll back together. Enforce shared invariants with database constraints or conditional writes.
- Keep each workflow's transitions, checks, and actions in one `StateWorkflow` definition. Bind it to the state field in the configuration with `JooqWorkflowDataStore` or `JpaWorkflowDataStore`, which enforces it on every update and drives the Kanban preview. Use `DynamicStateWorkflow` when transitions live in a table.
- Filter the records a user can access with the `visibleRecords` condition of `JooqDataStore` or `JpaRepositoryDataStore`, not in single routes. Background tasks need their own datastore without it.
- When several tenants share a database, use `JooqTenantDataStore` or `JpaTenantDataStore` for all their tables. Queries that read directly have to filter by tenant themselves.
- Record changes with an `AuditLog` in the `afterChange` hooks, and keep deleted records with `withTrash` of the datastore. Queries that read such a table directly have to leave out records with the deletion time set.
- Inject `CurrentUser` into the configuration and use `currentUser::id` instead of looking up the signed-in user.
- Don't catch an exception to return an empty result. Failed role lookups and unreadable values have to surface, and mistakes in the configuration belong in the startup checks (`FieldValidationStrategy`).
- The configuration is built once at startup. Put everything that depends on the user or the time into callbacks.
- With jOOQ, use `LowerCaseEnumConverter` for enums that the database stores in lower case. jOOQ's `EnumConverter` reads such values as empty.
- Move demo code to core only if it is framework plumbing. Business rules that cannot be abstracted stay in the demo.
- API clients only sign in with API keys (`Authorization: Bearer <key>`), never with a password. An application with `apiResources` needs `apiKeys(...)` and a page with `ApiKeysView`.
- For a standalone guest view with IAM enabled, use both `@AnonymousAllowed` and `Application.publicViews`. For a `PageRoute`, set `publicAccess(true)` instead. `hiddenInMenu` only controls navigation visibility.

**Use Vortex Forge views and factories for standard CRUD.** A demo workflow that coordinates multiple stores can use a plain Java application service to keep its business rules independent of the UI. The service writes through the configured `VortexDataStore` instances.

## Key pattern

```java
VortexDataStore<FieldType, ModelClass> dataStore = routeRenderer.dataStoreInstance();

ModelClass entity = dataStore.newInstance();
reflectionService.setValue(entity, field, value);
dataStore.insertRecord(entity);
```

## Terms

| Term | Meaning |
|------|---------|
| **Application** | Root of the configuration, returned by the application's `VortexConfigurationProvider` |
| **Datastore** | Access to one table, described by a `DataStoreConfig` with its fields. Not a Spring repository |
| **Route** | A page or menu entry, such as a grid, Kanban or form (`RouteRenderer`) |
| **Route factory** | Renders a route type (`VortexRouteFactory`) |
| **Element** | An input in a form, bound to a field of the datastore |
| **API resource** | Selected fields of a datastore, published for REST and GraphQL |

`InternalDynamicRoute` resolves the URL against the configuration at runtime, and the route factory creates the Vaadin component.

## JPA and jOOQ

| | JPA | jOOQ |
|---|-----|------|
| **Type parameters** of `VortexConfigurationProvider` | `JpaRepository<?, ?>, String, JpaRepository<?, ?>` | `TableRecord<?>, TableField<?, ?>, TableImpl<?>` |
| **Fields** | Found through annotations on the entities | Listed in `JooqDataStoreConfig` |
| **Datastore** | `JpaRepositoryDataStore` | `JooqDataStore` |
| **Complete example** | `ExampleJpaConfiguration` | `ExampleJooqConfiguration` |

Copy configuration from these two examples, which are compiled and tested.

## Modules

```
vortex-forge-root/
├── core/                    # Core framework, UI factories, config models, published resources
├── jpa/                     # JPA implementation with annotations
├── jooq/                    # jOOQ implementation with type-safety
├── security/
│   ├── core/               # Security framework integration, login and API sign-in
│   ├── userstore-local/    # Users and roles in the application's database
│   └── oidc/               # Login with an OpenID Connect provider
├── api/
│   ├── rest/               # REST endpoints for published resources
│   └── graphql/            # GraphQL endpoint for published resources
├── charts/
│   └── vega-lite/          # Optional Vega-Lite charts
├── test/                    # Published test helpers: browser tests, own database, API contracts, missing texts
├── ui-test-base/           # Browser tests that jpa and jooq share, not published
├── performance-test/        # Measures the examples with 100, 250 and 500 MB of data, not part of check
└── examples/
    ├── jpa-sqlite-example/     # All field and route types with JPA
    ├── jooq-sqlite-example/    # All field and route types with jOOQ
    ├── relayboard/             # Relayboard: 20 tables, custom fields, editable workflows
    ├── mergeyard/              # Mergeyard: 29 tables, GitHub-like, REST/GraphQL, Keycloak login
    ├── slotwell/               # Slotwell: 15 tables, appointments, multi-tenancy, public booking, REST/GraphQL
    ├── fader/                  # Fader: 7 tables, music library, mostly custom views
    └── ridgeline/              # Ridgeline: 6 tables, shop with checkout, staff board
```

### Core

```
core/src/main/java/com/github/appreciated/vortex_forge/core/
├── config/                          # Configuration models & route generation
│   ├── model/                       # POJOs (Application, RouteRenderer, etc.)
│   │   └── fields/                  # Field type definitions
│   ├── DynamicRouteGenerator.java   # VaadinServiceInitListener - registers routes
│   └── VortexPathToRouteResolver.java
│
├── service/
│   ├── VortexConfigurationProvider.java # Implemented by applications
│   ├── VortexConfigService.java # Gives core access to that configuration
│   ├── api/                         # Resource layer and versions for REST and GraphQL
│   └── validation/                  # Startup checks (texts, fields, roles)
│
├── workflow/                        # State workflows on datastores
├── data_provider/                   # Filterable data providers
├── file_provider/                   # Storage for uploaded files
│
├── entity/
│   ├── data_store/
│   │   └── VortexDataStore.java # Core CRUD interface (NOT Spring Repo!)
│   └── reflection/                  # Field access utilities
│
├── ui/
│   ├── actions/                     # Route actions (buttons)
│   ├── components/                  # Reusable Vaadin components
│   ├── factories/
│   │   ├── route/                   # Route factory implementations
│   │   │   ├── grid/               # GridRouteFactory
│   │   │   ├── list/               # ListRouteFactory
│   │   │   ├── kanban/             # KanbanFactory
│   │   │   ├── calendar/           # CalendarFactory
│   │   │   ├── form/               # FormRouteFactory, MultiFormRouteFactory
│   │   │   ├── master_detail/      # MasterDetailRouteFactory
│   │   │   ├── story_map/, tree_grid/, search/, page/, single_component/, custom/
│   │   │   └── submenu/            # SubmenuRouteFactory
│   │   ├── form/elements/          # Form field components
│   │   ├── dialog/                 # Dialog factories
│   │   └── item/                   # Card/item renderers
│   └── routes/
│       ├── InternalDynamicRoute.java    # Dynamic route resolver
│       └── ProxyRouterLayout.java       # Layout wrapper
│
└── security/                        # Security integration
```

## Commands

The build uses Gradle. Versions are in `gradle/libs.versions.toml`. Gradle itself has to run on the Java version of the project (`gradle/gradle-daemon-jvm.properties`), change both together. Otherwise the Vaadin plugin silently leaves styles and fonts out of the frontend.

```bash
sh ./gradlew check                                       # Everything, including browser tests
sh ./gradlew check -PrunUiTests=false                    # Without the browser tests of jpa, jooq and security
sh ./gradlew :jooq:test --tests '*JooqGridTest'          # One test class
sh ./gradlew :examples:mergeyard:bootRun                  # Run an example
sh ./gradlew :examples:mergeyard:bootJar                  # Package it as build/libs/*.jar in production mode
sh ./gradlew postgres                                    # Start PostgreSQL for the demos, happens automatically
sh ./gradlew mailpit                                     # Start Mailpit, which receives emails, on http://localhost:54326
sh ./gradlew :performance-test:fader                     # Measure an example, report in performance-test/build/reports
```

The five demos use PostgreSQL. Gradle starts it in the container `vortex-forge-postgres` with Podman or Docker, unless `POSTGRES_HOST` names a server. The two SQLite examples need no server.

The examples run Liquibase and the jOOQ code generation before compiling. Never edit generated classes. Add a changeset to `src/main/resources/db/changelog/V1.sql` instead; changing one that already ran makes Liquibase fail on existing local databases. Give every foreign key and the start field of every calendar an index.

## Tests

- CI skips the browser tests to save budget, so run the full `check` locally before committing. Don't add costly jobs to CI.
- Browser tests use Playwright. The abstract test in `ui-test-base` holds the logic, and `jpa` and `jooq` each extend it with their configuration and SQL data. Test core features with both. Helpers that applications can use belong into `test`, which is published.
- The recipes in `docs/COOKBOOK.md` are compiled in `CookbookRecipes` of the jOOQ example. Change both together.
- The datastore tests also run on PostgreSQL when `POSTGRES_TEST_URL` is set. Run them locally after changing a datastore; CI skips them:
  ```bash
  sh ./gradlew postgres
  export POSTGRES_TEST_URL='jdbc:postgresql://127.0.0.1:54320/postgres?user=postgres&password=postgres'
  sh ./gradlew :jooq:test --tests '*DataStorePostgresTest' :jpa:test --tests '*DataStorePostgresTest'
  ```
- Spring tests of the demos use `@ContextConfiguration(initializers = OwnDatabase.class)`, which gives them an empty database that is dropped afterwards.
- Tests of emails send them to Mailpit and read them through its API, see `AppointmentMailTest`. Don't mock the mail sender.
- Custom pages must not load whole tables. Check them with the performance test of the example after changing how they read data.
- The API descriptions in `examples/*/src/test/api` are compared with the running application. Accept an intended change with `UPDATE_API_CONTRACT=true`.

## Personas

After larger UI, UX or workflow changes in a demo or core, run the affected journeys using [docs/PERSONAS.md](docs/PERSONAS.md) and [docs/STORY_MAPS.md](docs/STORY_MAPS.md). Follow the documented guardrails for demos, roles, viewports, inputs, accessibility, locales, and exclusions.

Before setting up tools, inspect the affected code, entry points, fixtures, role configuration and existing tests. Trace the journey from its normal entry point to the implementation and record which files confirm the feature and mode exist. Identify what evidence the persona's outcome requires. Reuse the tools already available. Set up and preflight a new tool only when an in-scope story has a specific evidence gap. Vortex Forge generates no sound or audio cues. Fader playback stories use recorded or bundled tracks and may require listening evidence.

Generate fresh evidence during the run, mark unverified checks and record findings by persona in the guide. Report findings before editing code unless fixes are already authorized. Prioritize blockers and recurring friction. Fix shared defaults and usability or accessibility issues in core first, and keep domain-specific business rules in the demos.

## Texts

- When core shows a text by a fixed key, declare the key with `@UsesI18nKeys` on the configuration that leads to it. The startup check can't find it otherwise.
- Never hardcode visible texts in core. Code without a UI, such as datastores and workflows, rejects with `HookValidationException.ofKey` or `forFieldKey`, and the view translates the key.
- Validators of fields use `FieldValidator` with a key instead of a Vaadin validator with a fixed message.
- Every example has a `SmokeTest` that fails on missing texts through `ConfigurationI18nValidator.validateAndCollectErrors`. Add the text to every language of the example instead of relaxing the test. Store notifications as a key with `NotificationParameters`, never as a translated text. Texts of custom pages, emails and notifications belong in the bundles too; `SourceTexts.missing` checks their keys.

## Demo assets

- In IAM-enabled demos, serve public branding assets from `src/main/resources/static/VAADIN/branding`. Verify that the stylesheet, logo, and Lucide SVGs render in the browser, including on guest pages.

## Before you finish

1. Update both `jpa-sqlite-example` and `jooq-sqlite-example` when adding features.
2. Keep `vaadin { optimizeBundle = false }` in Vaadin app modules. Vaadin's static route scanner can't see dynamic routes.
3. Update `README.md` for user-facing changes, and this file if you learned something universally valuable. Add a record to `docs/adr` for decisions that are hard to change later.
4. Leave a clean working tree and commit when done.
