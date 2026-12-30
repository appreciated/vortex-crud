# Roadmap

Back to the [main README](README.md).

`vortex-crud` prioritizes a solid, predictable core with equal **JPA** and **jOOQ** support over adding half-finished features.

## 1. Foundation & Core Polish

- **Scalable Data Paths**: Filter and sort JSON-stored dynamic fields in the database (JSON functions or optional shadow/index columns), cache dynamic workflow/field definitions per request, and document a verified scale envelope (target: 10k+ records per board/grid).
- **First-Class Escape Hatches**: `FormLogic` already exists for form customization; document it as stable API, add typed accessors for form components, and offer helpers so `CustomRoute`/`CustomViewFactoryRoute` views can reuse datastores, permission checks, i18n, and navigation.
- **Smaller Demo Configurations**: Split large single-class demo configurations (up to ~1,500 lines in Mergeyard) into focused per-area modules.

## 2. High-Priority UI & Data Features

- **<a name="bulk-operations--multi-select-actions">Bulk Operations & Multi-Select Actions</a>**: `MultiEntityRouteAction` exists in core, but built-in Grid/List views don't support row selection yet. Add multi-select checkboxes, batch execution, confirmation dialogs, and progress feedback.
- **Inline Grid Editing**: Double-click cell editing with field-specific editors, validation, batch save, keyboard navigation, and undo/redo.
- **Comments Component**: Dedicated chronological/threaded comment stream bound to a child datastore, with author/timestamps, optional Markdown, inline compose, role-based edit/delete, and notification integration.
- **Labels / Tags Component**: Colored chip/pill input and rendering across grids, lists, Kanban cards, and forms, with searchable multi-select chip picker, color swatches from a color field, optional inline creation, and clickable filtering (for both many-to-many tables and multi-value fields).
- **Export & Import**: CSV/Excel/PDF export respecting active filters and sorting (plus template-based PDF reports); bulk CSV/Excel/JSON import with field mapping, preview, validation, and conflict handling.
- **Advanced Filter Builder**: Visual AND/OR filter builder with field-specific operators, saved presets, and shareable filter URLs.
- **Declarative Charts**: [Vega-Lite](charts/vega-lite/README.md) charts and responsive dashboard layouts already exist; still open: bind charts directly to datastores with database-side aggregation, reusable templates, and renaming `demo-dashboard` styles into supported API.

## 3. Route, Field & Validation Enhancements

- **Routes**: `TreeGridRoute` already supports hierarchical trees and per-row child creation. Still open: drag-and-drop reparenting, inline node editing, and breadcrumbs. Add `ReportRoute` for parameterized/scheduled reports, and count badges on prefiltered routes (`filters(...)` is already implemented).
- **Settings Route**: Android Preference-style settings screen with categorized sections, title + summary rows, inline toggles/selects/inputs, instant save or section save, role-based visibility per setting, and nested sub-screens for application, user, or scoped settings (for example Mergeyard's repository settings).
- **Validation**: Cross-field, conditional, dependent-field, and async (uniqueness/external) validation.
- **Additional Field Types**: `TimeField`, `DurationField`, `CurrencyField`, `PhoneField`, `URLField`, `ColorField`, `JSONField`, `CodeField`, `RatingField`, `SliderField`.
- **Collection Editing**: Spreadsheet-style editing, drag-and-drop reordering, bulk actions, filtering, and sorting inside collections.

## 4. Security, APIs & Integrations

- **Security**: Field-level hiding (`Field` `writeRoles`/`readOnlyRoles`) and read-only overrides (`readOnlyForRoles`) are already implemented; still open: OIDC JWT bearer auth for APIs alongside API keys, API key expiry & scopes, SAML 2.0 / LDAP modules, MFA, and hierarchical role inheritance.
- **API Enhancements**: Forms and [published resources](api/README.md) already share datastore field `required`/`validators` and roles; still open: sorting and non-equality filters, field-type changes and resource renames between [API versions](api/README.md#api-versions), built-in per-API-key version usage statistics and deprecation notices, CORS, rate limiting, GraphQL reference traversal, and subscriptions.
- **MCP Server & WebMCP**: Opt-in [Model Context Protocol](https://modelcontextprotocol.io) module generating search/CRUD/workflow tools directly from [published resources](api/README.md) under the caller's permissions, plus an experimental [WebMCP](https://github.com/webmachinelearning/webmcp) browser prototype once the spec stabilizes.
- **Message Bus & Webhooks**: Outbox-backed record and workflow events (Kafka/RabbitMQ) shaped by [published resources](api/README.md) and [API versions](api/README.md#api-versions), with webhook delivery, retries, and signatures.

## 5. History, Performance & Developer Experience

- **Entity Versioning, Audit Logging & Soft Delete**: Automatic version snapshots with diff/rollback; full audit log (who/what/when/before-after) with retention and export; soft delete with trash/restore and auto-purge.
- **Performance**: [performance-test](performance-test/README.md) already detects repeated SQL (N+1), slow queries, and unindexed foreign keys; still open: index recommendations for filter/search/order columns, query result caching, smaller Vaadin production bundles (removing `optimizeBundle = false`), and lazy-loaded form sections.
- **UI/UX**: Light/dark mode toggle already exists; still open: optional right-hand Context Zone / Inspector Rail for detail forms (metadata like status, priority, assignee, milestone, labels alongside the main content and bottom comments, low priority), white-label theming, mobile/tablet polish, WCAG 2.1 AA accessibility, and email/push notification preferences.
- **Developer Experience**: Add `Jooq*`/`Jpa*` syntactic-sugar wrappers for the remaining route types (`CustomRoute`, `CustomViewFactoryRoute`, `MultiFormRoute`, `PageRoute`, `SearchRoute`); configuration cookbook & ADRs; ready-made non-DB `VortexCrudDataStore` adapters (REST, filesystem, in-memory).
