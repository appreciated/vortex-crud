# Roadmap

Back to the [main README](README.md).

`vortex-crud` prioritizes a solid, predictable core with equal **JPA** and **jOOQ** support over adding half-finished features.

## 1. Partial Adoption & Embedding

- **Scoped `Application.basePath(...)`**: Optional URL prefix (for example `admin`) that automatically scopes all generated CRUD routes and internal links under a subpath of an existing Spring Boot / Vaadin application.
- **Embeddable CRUD Widgets**: Lightweight `VortexCrudEmbed` helpers to render a generated grid or form directly inside a tab, dialog, or custom `@Route` view without routing through `InternalDynamicRoute`.

## 2. Route, Field & Validation Enhancements

- **Routes**: `TreeGridRoute` already supports hierarchical trees and per-row child creation. Still open: drag-and-drop reparenting, inline node editing, and breadcrumbs. Add `ReportRoute` for parameterized/scheduled reports, and count badges on prefiltered routes (`filters(...)` is already implemented).
- **Settings Route**: Android Preference-style settings screen with categorized sections, title + summary rows, inline toggles/selects/inputs, instant save or section save, role-based visibility per setting, and nested sub-screens for application, user, or scoped settings (for example Mergeyard's repository settings).
- **Form & Field Help Texts**: Optional i18n help text banner above forms (`FormRoute`) and per-field helper text / tooltip (`FormElement`) rendered through Vaadin's native helper-text slots.
- **Validation**: Cross-field, conditional, dependent-field, and async (uniqueness/external) validation.
- **Additional Field Types**: `TimeField`, `DurationField`, `CurrencyField`, `PhoneField`, `URLField`, `ColorField`, `JSONField`, `CodeField`, `RatingField`, `SliderField`.
- **Collection Editing**: Spreadsheet-style editing, drag-and-drop reordering, bulk actions, filtering, and sorting inside collections.
- **Export, Import & Filters (Next Tier)**: Template-based PDF reports, saved filter presets, OR-group filter trees, and clickable chip-to-filter in grids/Kanban cards.

## 3. Security, APIs & Integrations

- **Security**: Field-level hiding (`Field` `writeRoles`/`readOnlyRoles`) and read-only overrides (`readOnlyForRoles`) are already implemented; still open: OIDC JWT bearer auth for APIs alongside API keys, API key expiry & scopes, SAML 2.0 / LDAP modules, MFA, and hierarchical role inheritance.
- **API Enhancements**: Forms and [published resources](api/README.md) already share datastore field `required`/`validators` and roles; still open: sorting and non-equality filters, field-type changes and resource renames between [API versions](api/README.md#api-versions), built-in per-API-key version usage statistics and deprecation notices, CORS, rate limiting, GraphQL reference traversal, and subscriptions.
- **MCP Server & WebMCP**: Opt-in [Model Context Protocol](https://modelcontextprotocol.io) module generating search/CRUD/workflow tools directly from [published resources](api/README.md) under the caller's permissions, plus an experimental [WebMCP](https://github.com/webmachinelearning/webmcp) browser prototype once the spec stabilizes.
- **Message Bus & Webhooks**: Outbox-backed record and workflow events (Kafka/RabbitMQ) shaped by [published resources](api/README.md) and [API versions](api/README.md#api-versions), with webhook delivery, retries, and signatures.

## 4. History, Performance & Developer Experience

- **Entity Versioning, Audit Logging & Soft Delete**: Automatic version snapshots with diff/rollback; full audit log (who/what/when/before-after) with retention and export; soft delete with trash/restore and auto-purge.
- **Performance**: [performance-test](performance-test/README.md) already detects repeated SQL (N+1), slow queries, and unindexed foreign keys, and `JsonRouteFilter` + `RequestScopedCache` handle DB-side JSON filtering and per-request caching. Still open: DB-side sorting on JSON fields / optional shadow columns, index recommendations for filter/search/order columns, query result caching, smaller Vaadin production bundles (removing `optimizeBundle = false`), and lazy-loaded form sections.
- **UI/UX**: Light/dark mode toggle already exists; still open: optional right-hand Context Zone / Inspector Rail for detail forms (metadata like status, priority, assignee, milestone, labels alongside the main content and bottom comments, low priority), white-label theming, mobile/tablet polish, WCAG 2.1 AA accessibility, and email/push notification preferences.
- **Developer Experience**: Add `Jooq*`/`Jpa*` syntactic-sugar wrappers for the remaining route types (`CustomRoute`, `CustomViewFactoryRoute`, `MultiFormRoute`, `PageRoute`, `SearchRoute`); configuration cookbook & ADRs; ready-made non-DB `VortexCrudDataStore` adapters (REST, filesystem, in-memory).
