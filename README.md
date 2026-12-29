# vortex-crud 
<img width="120px" alt="vortex-crud Logo" src="vortex-crud.png"/>

This is a high-level framework built on top of Vaadin Flow, designed to simplify the creation of CRUD applications relying on relationships between data. It uses a declarative configuration approach to define routes, UI components, entities, relationships, and data bindings, reducing the need for manual coding. By providing multiple abstraction layers, `vortex-crud` leverages Vaadin Flow to dynamically generate routes and offers default implementations for UI representation, allowing developers to quickly build and manage CRUD interfaces with minimal effort.

Beyond basic CRUD, the framework makes it easy to interconnect and navigate relational data—linking entities like users with roles or products with categories—and to edit that data through multiple interfaces such as forms, grids, cards, kanban boards, or master–detail views.

Thanks to its **modular** design, `vortex-crud` allows developers to fully customize the user interface using Vaadin components. This provides high flexibility in designing the frontend while still benefiting from the default implementations of `vortex-crud`, which can be extended or replaced as needed.

To keep route configuration lean and type-safe, renderer-specific models such as `GridRoute` and `KanbanRoute` implement the small `RouteRenderer` interface.

## Table of Contents

1. **[Introduction](#introduction)**
2. **[Modules & Documentation](#modules)**
3. **[Examples & Demos](#examples)**
4. **[Quick Start & Development](#further-development)**
5. **[Roadmap](#roadmap)**
6. **[Contributing](#contributing)**

# <a name="introduction">Introduction</a>

`vortex-crud` was inspired by systems like [Directus](https://github.com/directus/directus), but relies on static Java configuration instead of a no-code metadata layer. It builds on **Spring Boot**, **Vaadin Flow**, and your choice of **JPA** or **jOOQ** — both equally supported — so you can keep full Java control and mix declarative CRUD views with custom Vaadin pages whenever needed.

### Key Capabilities

- **Declarative Routes & Forms**: Grids, Cards, Kanban boards, Story Maps, TreeGrids, Calendars, Master-Detail, Forms, Multi-Forms, Form Slides, Submenus, Global Search, and custom/public pages ([core/README.md](core/README.md)).
- **Equal JPA & jOOQ Support**: Both backends share the `VortexCrudDataStore` abstraction with lifecycle hooks, transactions, lost-update protection, conditional updates, record-level visibility, and state workflows ([jpa/README.md](jpa/README.md), [jooq/README.md](jooq/README.md)).
- **Security & Access Control**: Optional local user store, OpenID Connect (Keycloak, Entra ID, Okta, Authentik), `ApplicationRole` enums, contextual roles, route/field/form/record-level permissions, and user disabling ([security/README.md](security/README.md)).
- **REST & GraphQL APIs**: Publish selected fields with API keys, API versioning, OpenAPI, and GraphQL schemas following the same rules as the UI ([api/README.md](api/README.md)).
- **Charts, Dynamic Fields & Testing**: Opt-in Vega-Lite charts ([charts/vega-lite/README.md](charts/vega-lite/README.md)), JSON-backed dynamic fields, Playwright UI test base ([ui-test-base/README.md](ui-test-base/README.md)), and OpenTelemetry performance tests ([performance-test/README.md](performance-test/README.md)).

# <a name="modules">Modules & Documentation</a>

| Module | Description | Documentation |
| --- | --- | --- |
| **`core`** | Routes, inputs, UI components/actions, hooks, transactions, concurrent edit guards, workflows, architecture & type-safety guarantees | [core/README.md](core/README.md) |
| **`jooq`** | jOOQ datastore, codegen-based configuration, conditional updates, workflows, `LowerCaseEnumConverter` | [jooq/README.md](jooq/README.md) |
| **`jpa`** | Spring Data JPA datastore, entity field annotations, conditional updates, workflows, Hibernate tips | [jpa/README.md](jpa/README.md) |
| **`security`** | `security:core`, `security:userstore-local`, `security:oidc` — IAM, role enums, OIDC/Keycloak, granular permissions | [security/README.md](security/README.md) |
| **`api`** | `api:rest` and `api:graphql` — resource publishing, API keys, OpenAPI, GraphQL schema, API versioning | [api/README.md](api/README.md) |
| **`charts:vega-lite`** | Opt-in Vega-Lite charts and dashboard layouts | [charts/vega-lite/README.md](charts/vega-lite/README.md) |
| **`ui-test-base`** | Shared Playwright browser test infrastructure and API contract verification | [ui-test-base/README.md](ui-test-base/README.md) |
| **`performance-test`** | Automated 100–500 MB database benchmarks and SQL trace analysis | [performance-test/README.md](performance-test/README.md) |

For an introduction to the repository structure and developer workflow, see [DEV_README.md](DEV_README.md).

# <a name="examples">Examples & Demos</a>

See [examples/DEMO_OVERVIEW.md](examples/DEMO_OVERVIEW.md) for screenshots, feature coverage, and test scenarios across all demos.

### Feature Showcases (SQLite, no database server required)

- **[jOOQ SQLite Example](examples/jooq-sqlite-example)** — Complete reference for jOOQ: all field and route types, relationships, security, and API contract tests.
- **[JPA SQLite Example](examples/jpa-sqlite-example)** — Matching reference for JPA using entity annotations and Spring Data repositories.

### Domain-Specific Demos (PostgreSQL)

- **[Relayboard](examples/relayboard/README.md)** — Project management: project/task hierarchies, User Story Map, TreeGrid, dynamic workflows, time tracking, and custom fields.
- **[Mergeyard](examples/mergeyard/README.md)** — GitHub/GitLab-style platform: repositories, issues, pull requests, Git/SSH, CI pipelines, REST/GraphQL APIs, Keycloak OIDC, and custom fields.
- **[Slotwell](examples/slotwell/README.md)** — Resource & appointment planner: calendar scheduling, conflict/working-hours validation, recurrence, public booking links.
- **[Fader](examples/fader/README.md)** — Music library: persistent audio player, searchable catalog, ordered playlists, likes, listening history, and uploads.
- **[Ridgeline](examples/ridgeline/README.md)** — Shop: catalog, product variants, cart, checkout with conditional stock updates, and staff fulfillment board.

# <a name="further-development">Quick Start & Development</a>

1. **Install Java 21**, and **Podman or Docker** (for the PostgreSQL demos; the two SQLite examples need no server).
2. **Run an example** from the repository root and open [http://localhost:8080](http://localhost:8080):

   ```bash
   sh ./gradlew :examples:jooq-sqlite-example:bootRun
   # or
   sh ./gradlew :examples:jpa-sqlite-example:bootRun
   ```

   On Windows, use `gradlew.bat`.
3. **Run all checks** (including Playwright browser tests):

   ```bash
   sh ./gradlew check
   # Skip browser tests:
   sh ./gradlew check -PrunUiTests=false
   ```

For PostgreSQL demos, Gradle starts container `vortex-crud-postgres` on port `54320` (or set `POSTGRES_HOST` to use your own server). See [DEV_README.md](DEV_README.md), [ui-test-base/README.md](ui-test-base/README.md), and [performance-test/README.md](performance-test/README.md) for testing and benchmarking details.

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
- Changes of field types between [API versions](api/README.md#api-versions)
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
- Describe the content of an event with the fields of the [published resources](api/README.md), so that internal columns stay internal and [API versions](api/README.md#api-versions) apply to events too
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
- **Database index recommendations**: Suggest indexes for filter, search and order fields. The [performance tests](performance-test/README.md) already report references without an index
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

# <a name="contributing">Contributing</a>
`vortex-crud` is open-source and welcomes contributions! If you’d like to contribute, open an issue and let's discuss.
