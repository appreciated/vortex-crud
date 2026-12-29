# Roadmap

Back to the [main README](README.md).

`vortex-crud` prioritizes a solid, predictable core with equal **JPA** and **jOOQ** support over adding half-finished features.

## 1. Foundation & Core Polish

- **Scoped Sidebar Navigation (Mergeyard)**: Unlike the other demos where the left sidebar is global, Mergeyard's menu should always reflect the currently selected project (repository) or project group (organization). Add reusable framework support for context-scoped sidebar navigation.
- **Scalable Data Paths**: Filter and sort JSON-stored dynamic fields in the database (JSON functions or optional shadow/index columns), cache dynamic workflow/field definitions per request, and document a verified scale envelope (target: 10k+ records per board/grid).
- **First-Class Escape Hatches**: Document `FormLogic` as stable API, provide typed accessors for form components, and offer helpers so `CustomRoute`/`CustomViewFactoryRoute` views can reuse datastores, permission checks, i18n, and navigation.
- **Schema Evolution & Migrations**: Diff declared configuration/entities against the database to draft Liquibase changesets, add a one-command migrate → jOOQ codegen workflow, extend startup schema validation (today JPA-only via Hibernate) to jOOQ, and lint destructive changes.
- **Smaller Demo Configurations**: Split large single-class demo configurations (up to ~1,500 lines in Mergeyard) into focused per-area modules.

## 2. High-Priority UI & Data Features

- **<a name="bulk-operations--multi-select-actions">Bulk Operations & Multi-Select Actions</a>**: Row selection checkboxes in Grid/List views, declarative `MultiEntityRouteAction` batch actions, confirmation dialogs, and progress feedback.
- **Inline Grid Editing**: Double-click cell editing with field-specific editors, validation, batch save, keyboard navigation, and undo/redo.
- **Comments Component**: Dedicated chronological/threaded comment stream bound to a child datastore, with author/timestamps, optional Markdown, inline compose, role-based edit/delete, and notification integration.
- **Labels / Tags Component**: Colored pill/badge rendering across grids, lists, Kanban cards, and forms, with searchable multi-select picker, color swatches, optional inline creation, and clickable filtering (for both many-to-many tables and multi-value fields).
- **Export & Import**: CSV/Excel/PDF export respecting active filters and sorting (plus template-based PDF reports); bulk CSV/Excel/JSON import with field mapping, preview, validation, and conflict handling.
- **Advanced Filter Builder**: Visual AND/OR filter builder with field-specific operators, saved presets, and shareable filter URLs.
- **Declarative Charts**: Bind [Vega-Lite](charts/vega-lite/README.md) charts directly to datastores with database-side aggregation and reusable templates; rename `demo-dashboard` styles into supported API.

## 3. Route, Field & Validation Enhancements

- **Routes**: `TreeGridRoute` drag-and-drop reparenting, inline node editing, and breadcrumbs; dedicated `ReportRoute` for parameterized and scheduled reports; count badges on prefiltered routes.
- **Validation**: Cross-field, conditional, dependent-field, and async (uniqueness/external) validation.
- **Additional Field Types**: `TimeField`, `DurationField`, `CurrencyField`, `PhoneField`, `URLField`, `ColorField`, `JSONField`, `CodeField`, `RatingField`, `SliderField`.
- **Collection Editing**: Spreadsheet-style editing, drag-and-drop reordering, bulk actions, filtering, and sorting inside collections.

## 4. Security, APIs & Integrations

- **Security**: OIDC JWT bearer auth for APIs alongside API keys, API key expiry & scopes, SAML 2.0 / LDAP modules, MFA, hierarchical role inheritance, role-based field hiding (beyond `readOnlyForRoles`), and dynamic runtime permissions.
- **Resource Layer & APIs**: Share required-field/validator rules between forms and [published resources](api/README.md); sorting and non-equality filters; field-type changes between [API versions](api/README.md#api-versions); CORS, rate limiting, GraphQL reference traversal, and subscriptions.
- **MCP Server & WebMCP**: Opt-in [Model Context Protocol](https://modelcontextprotocol.io) module generating search/CRUD/workflow tools directly from [published resources](api/README.md) under the caller's permissions, plus an experimental [WebMCP](https://github.com/webmachinelearning/webmcp) browser prototype once the spec stabilizes.
- **Message Bus & Webhooks**: Outbox-backed record and workflow events (Kafka/RabbitMQ) shaped by [published resources](api/README.md) and [API versions](api/README.md#api-versions), with webhook delivery, retries, and signatures.

## 5. History, Performance & Developer Experience

- **Entity Versioning, Audit Logging & Soft Delete**: Automatic version snapshots with diff/rollback; full audit log (who/what/when/before-after) with retention and export; soft delete with trash/restore and auto-purge.
- **Performance**: N+1 detection, query result caching, index recommendations (extending [performance-test](performance-test/README.md)), smaller Vaadin production bundles (removing `optimizeBundle = false`), and lazy-loaded form sections.
- **UI/UX**: White-label theming, mobile/tablet polish, WCAG 2.1 AA accessibility, and email/push notification preferences.
- **Developer Experience**: Complete `Jooq*`/`Jpa*` syntactic-sugar layer, configuration cookbook & ADRs, custom non-DB datastore support, and starter templates (CMS, e-commerce, project management, CRM, help desk).
