# Roadmap

Back to the [main README](README.md).

`vortex-crud` prioritizes a solid, predictable core with equal **JPA** and **jOOQ** support over adding half-finished features.

## 1. Route, Collection & Reporting Enhancements

- **Routes**: `TreeGridRoute` supports hierarchical trees, per-row child creation, and drag-and-drop reparenting; still open: inline node editing and hierarchy breadcrumbs. Add `ReportRoute` for parameterized/scheduled reports.
- **Collection Editing**: Spreadsheet-style editing, drag-and-drop reordering, bulk actions, filtering, and sorting inside collections.
- **Export, Import & Filters (Next Tier)**: Template-based PDF reports, saved filter presets, and clickable chip-to-filter in grids/Kanban cards (`OrRouteFilter` and `ComparisonRouteFilter` are already implemented).

## 2. Security, APIs & Integrations

- **Security**: Field-level hiding (`Field` `writeRoles`/`readOnlyRoles`) and read-only overrides (`readOnlyForRoles`) are already implemented; still open: OIDC JWT bearer auth for APIs alongside API keys, API key expiry & scopes, SAML 2.0 / LDAP modules, MFA, and hierarchical role inheritance.
- **API Enhancements**: Forms and [published resources](api/README.md) already share datastore field `required`/`validators` and roles; still open: sorting and non-equality filters, field-type changes and resource renames between [API versions](api/README.md#api-versions), built-in per-API-key version usage statistics and deprecation notices, CORS, rate limiting, GraphQL reference traversal, and subscriptions.
- **MCP Server & WebMCP**: Opt-in [Model Context Protocol](https://modelcontextprotocol.io) module generating search/CRUD/workflow tools directly from [published resources](api/README.md) under the caller's permissions, plus an experimental [WebMCP](https://github.com/webmachinelearning/webmcp) browser prototype once the spec stabilizes.
- **Message Bus & Webhooks**: Outbox-backed record and workflow events (Kafka/RabbitMQ) shaped by [published resources](api/README.md) and [API versions](api/README.md#api-versions), with webhook delivery, retries, and signatures.

## 3. History, Performance & Developer Experience

- **Entity Versioning, Audit Logging & Soft Delete**: Automatic version snapshots with diff/rollback; full audit log (who/what/when/before-after) with retention and export; soft delete with trash/restore and auto-purge.
- **Performance**: [performance-test](performance-test/README.md) already detects repeated SQL (N+1), slow queries, and unindexed foreign keys, and `JsonRouteFilter` + `RequestScopedCache` handle DB-side JSON filtering and per-request caching. Still open: DB-side sorting on JSON fields / optional shadow columns, index recommendations for filter/search/order columns, query result caching, smaller Vaadin production bundles (removing `optimizeBundle = false`), and lazy-loaded form sections.
- **UI/UX**: Light/dark mode toggle already exists; still open: optional right-hand Context Zone / Inspector Rail for detail forms (metadata like status, priority, assignee, milestone, labels alongside the main content and bottom comments, low priority), white-label theming, mobile/tablet polish, WCAG 2.1 AA accessibility, and email/push notification preferences.
- **Developer Experience**: Add `Jooq*`/`Jpa*` syntactic-sugar wrappers for the remaining route types (`CustomRoute`, `CustomViewFactoryRoute`, `MultiFormRoute`, `PageRoute`, `SearchRoute`); configuration cookbook & ADRs; ready-made non-DB `VortexCrudDataStore` adapters (REST, filesystem, in-memory).
