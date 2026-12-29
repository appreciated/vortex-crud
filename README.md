# vortex-crud

<img width="120px" alt="vortex-crud Logo" src="vortex-crud.png"/>

A declarative CRUD framework for **Spring Boot** and **Vaadin Flow** with equal support for **JPA** and **jOOQ**. Describe your datastores, routes, forms, workflows, and permissions in Java — `vortex-crud` validates the configuration at startup, renders the UI, and publishes REST & GraphQL APIs under the same rules.

## Highlights

- **Declarative UI, full Java control**: Grids, card lists, Kanban boards, Story Maps, TreeGrids, Calendars, Master-Detail, forms, multi-forms, slide panels, submenus, and search — freely mixable with custom Vaadin views.
- **Equal JPA & jOOQ backends**: Both implement `VortexCrudDataStore` with lifecycle hooks, multi-store transactions, lost-update protection, atomic conditional updates, record-level visibility, and state workflows.
- **Built-in safety**: Compile-time configuration builders and `ApplicationRole` enums, startup checks for fields/types/selects/roles/workflows, and descriptive runtime errors.
- **Security & APIs**: Optional local user store, OpenID Connect (Keycloak, Entra ID, Okta, Authentik), granular route/field/form/record permissions, plus REST and GraphQL publishing with API keys, OpenAPI, and API versioning.
- **Extensible**: Dynamic JSON-backed fields, runtime-editable state workflows, opt-in Vega-Lite charts, Playwright UI test base, and OpenTelemetry performance benchmarks.

## Modules & Documentation

| Module | What it covers | Docs |
| --- | --- | --- |
| **`core`** | Routes, inputs, UI actions & components, hooks, transactions, concurrent edits, workflows, architecture & type safety | [core/README.md](core/README.md) |
| **`jooq`** | jOOQ datastore, codegen setup, conditional updates, workflows, `LowerCaseEnumConverter` | [jooq/README.md](jooq/README.md) |
| **`jpa`** | Spring Data JPA datastore, entity field annotations, conditional updates, workflows, Hibernate tips | [jpa/README.md](jpa/README.md) |
| **`security`** | `security:core`, `security:userstore-local`, `security:oidc` — IAM, role enums, OIDC/Keycloak, permissions | [security/README.md](security/README.md) |
| **`api`** | `api:rest` and `api:graphql` — resource publishing, API keys, OpenAPI, GraphQL schema, API versioning | [api/README.md](api/README.md) |
| **`charts:vega-lite`** | Opt-in Vega-Lite charts and dashboard layouts | [charts/vega-lite/README.md](charts/vega-lite/README.md) |
| **`ui-test-base`** | Shared Playwright browser test base and API contract testing | [ui-test-base/README.md](ui-test-base/README.md) |
| **`performance-test`** | Automated 100–500 MB database benchmarks and SQL trace analysis | [performance-test/README.md](performance-test/README.md) |

For repository layout and contributor guidelines, see [DEV_README.md](DEV_README.md).

## Examples & Demos

See [examples/DEMO_OVERVIEW.md](examples/DEMO_OVERVIEW.md) for screenshots and feature coverage across all apps.

- **SQLite feature showcases** (no database server needed): [jOOQ SQLite Example](examples/jooq-sqlite-example) · [JPA SQLite Example](examples/jpa-sqlite-example)
- **PostgreSQL domain demos**:
  - [Relayboard](examples/relayboard/README.md) — Project management (Story Map, TreeGrid, dynamic workflows, custom fields, time tracking)
  - [Mergeyard](examples/mergeyard/README.md) — GitHub/GitLab-style platform (repositories, issues, PRs, Git/SSH, pipelines, REST/GraphQL, Keycloak)
  - [Slotwell](examples/slotwell/README.md) — Resource & appointment planner (calendar, conflict validation, recurrence, public booking)
  - [Fader](examples/fader/README.md) — Music library (persistent audio player, searchable catalog, ordered playlists, uploads)
  - [Ridgeline](examples/ridgeline/README.md) — Shop (catalog, variants, cart, checkout with conditional stock updates, staff board)

## Quick Start

Requires **Java 21** (and Podman or Docker for the PostgreSQL demos; the SQLite examples need no server).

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

On Windows, use `gradlew.bat`. For PostgreSQL demos, Gradle starts container `vortex-crud-postgres` on port `54320` (or set `POSTGRES_HOST` to use your own server).

## Roadmap & Contributing

Planned work — including scoped sidebar navigation for Mergeyard, bulk operations, inline grid editing, comments & labels components, MCP/event integrations, versioning, and audit logging — is tracked in [ROADMAP.md](ROADMAP.md).

Contributions are welcome — open an issue to discuss ideas or changes.
