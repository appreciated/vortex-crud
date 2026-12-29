# Roadmap

Back to the [main README](README.md).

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

Change is the hardest part of the current model: every schema change requires a hand-written Liquibase changeset, a jOOQ regeneration, and a matching configuration update — three artifacts that must stay in sync manually:
- Config-first migration drafting: diff the declared configuration/entities against the actual schema and generate Liquibase changeset drafts for review
- One-command change workflow: apply changeset → regenerate jOOQ classes → surface the config locations that need updating
- Extend startup schema validation (today JPA-only via Hibernate `validate`) to the jOOQ side with actionable mismatch errors
- Lean on dynamic fields and `DynamicStateWorkflow` for the volatile parts of a domain; reserve real migrations for structural changes
- Migration linting: catch destructive changes (dropped columns with data, type narrowing) before they run

**Value**: A framework for evolving internal tools is judged by the cost of change, not the cost of the first version.

## 🎯 High Priority Features

### Bulk Operations & Multi-Select Actions
**Impact**: High | **Effort**: Medium

- Multi-select checkboxes in Grid/List views
- Batch actions (delete, update fields, assign categories, etc.)
- Declarative bulk action configuration
- Confirmation dialogs for destructive operations
- Progress indicators for long-running bulk operations

### Export Features
**Impact**: High | **Effort**: Medium

- Export current view to CSV, Excel, PDF
- Respect active filters and sorting
- Custom column selection, template-based PDF reports, scheduled exports

### Advanced Filter Builder UI
**Impact**: High | **Effort**: Medium

- Visual filter builder with AND/OR conditions and field-specific operators
- Save/load filter presets, shareable filter URLs, quick filters

### Declarative Charts
**Impact**: Medium | **Effort**: Medium

The opt-in [Vega-Lite module](charts/vega-lite/README.md) renders charts from specifications that application code fills with data. Still open:
- Bind charts to configured data stores instead of passing rows by hand
- Aggregate in the database rather than loading all rows into memory
- Reusable chart templates for common cases

### Inline Grid Editing
**Impact**: Medium | **Effort**: Medium

Planned support for editing fields directly in a grid:
- Double-click cell to edit in place with field-specific inline editors
- Client-side and server-side validation, batch save, keyboard navigation, undo/redo

### Comments Component
**Impact**: Medium | **Effort**: Medium

A dedicated comments component for records instead of modeling comments as a generic child list:
- Chronological or threaded comment stream bound to a child datastore
- Author avatar/name, relative timestamps, and optional Markdown rendering
- Inline compose box with role-based edit and delete permissions
- Optional mentions and integration with the notification panel

### Labels / Tags Component
**Impact**: Medium | **Effort**: Low

A dedicated labels and tags component for categorizing records:
- Colored pill/badge rendering in grids, lists, Kanban cards, and forms
- Searchable multi-select picker with color swatches and optional inline label creation
- Works with both many-to-many label tables and multi-value fields
- Clickable label filtering in collection views

## 🚀 New Route Types

### TreeGrid Enhancements
`TreeGridRoute` already shows hierarchical data with expandable nodes and per-row child creation. Still open: drag-and-drop reordering/reparenting, inline node editing, breadcrumb navigation.

### Responsive Dashboard Grid
Dashboards stay custom pages using the [Vega-Lite module](charts/vega-lite/README.md) layout. Still open: rename `demo-dashboard` styles and document as supported API.

### Report Route
Parameter-based report generation, template layouts, multi-format export, scheduled generation, and report history.

## 🔧 Enhanced Features

- **Import Features**: Bulk CSV/Excel/JSON import with field mapping, preview, validation, and conflict resolution.
- **Enhanced Validation**: Cross-field, async (uniqueness/external API), conditional, and dependent-field validation.
- **Additional Field Types**: `TimeField`, `DurationField`, `CurrencyField`, `PhoneField`, `URLField`, `ColorField`, `JSONField`, `CodeField`, `RatingField`, `SliderField`.
- **Collection Editing Enhancements**: Spreadsheet-style editing, drag-and-drop reordering, bulk operations, filtering, and sorting.

## 🔐 Security & Authentication

- **Enhanced Auth**: API access with [OpenID Connect](security/README.md#sign-in-with-openid-connect) tokens/roles, SAML 2.0 & LDAP modules, MFA.
- **Advanced Authorization**: Hierarchical role inheritance, hiding fields by role (`readOnlyForRoles` already makes them read-only), dynamic runtime permissions, audit trail.

## 🔌 API & Integration

- **Resource Layer**: Share required-field/validator rules between forms and [published resources](api/README.md); resolve user permissions once per request; sorting and non-equality filters.
- **REST & GraphQL Enhancements**: OIDC JWT auth alongside API keys, API key expiry & scopes, rate limiting, field-type changes between [API versions](api/README.md#api-versions), CORS, GraphQL reference traversal, subscriptions.
- **MCP Server for AI Agents**: Opt-in [Model Context Protocol](https://modelcontextprotocol.io) module generating search/CRUD/workflow tools directly from [published resources](api/README.md) with user auth and audit logging.
- **WebMCP Support**: Browser-session tools via [WebMCP](https://github.com/webmachinelearning/webmcp) reusing MCP definitions once the browser API stabilizes.
- **Message Bus & Webhooks**: Outbox-backed record/workflow events (Kafka/RabbitMQ) shaped by [published resources](api/README.md) and [API versions](api/README.md#api-versions), plus webhook delivery with retries and signatures.

## 📊 Advanced Features

- **Entity Versioning** (*Planned*): Automatic snapshots, version comparison UI, rollback, metadata.
- **Full Audit Logging** (*Planned*): Who changed what and when, before/after diffs, admin UI, retention, export.
- **Soft Delete** (*Planned*): Logical deletion, trash/restore, auto-purge, show/hide deleted filter.
- **Prefiltered Routes** (*Partly implemented*): Routes accept `filters(...)`; still open: count badges for filtered views.

## ⚡ Performance, UI/UX & Developer Experience

- **Performance**: N+1 detection, query result caching, index recommendations (the [performance tests](performance-test/README.md) already report unindexed references), smaller Vaadin production bundles (removing `optimizeBundle = false`), lazy-loaded form sections.
- **UI/UX**: Theme system / white-labeling, mobile/tablet polish, WCAG 2.1 AA accessibility.
- **Developer Experience**: Complete `Jooq*`/`Jpa*` syntactic-sugar layer, configuration cookbook & ADRs, starter templates (CMS, e-commerce, project management, CRM, help desk), custom non-DB repositories, email/push notification preferences.
