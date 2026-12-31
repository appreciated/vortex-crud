# Roadmap

Back to the [main README](README.md).

`vortex-crud` prioritizes a solid, predictable core with equal **JPA** and **jOOQ** support over adding half-finished features. Items are ordered by priority (**Now → Next → Later**) and scoped as single, self-contained deliverables.

## Now — Foundations for Large Applications

These come first and in this order. Large applications often need them.

### Audit Log, Soft Delete & API Permissions
- [ ] Audit log (who, what, when, before/after diff) with retention policy and export
- [ ] Soft delete with trash view, restore action, and scheduled auto-purge
- [ ] API key expiration dates and per-key permission scopes

### Filtering
- [ ] Two modes, chosen per route, on one shared filter model, so that links, presets and exports work the same in both
  - [ ] **In the table:** a filter per column in its header, extending `filterableColumns`: a popup with the values and their counts, a range for numbers and dates, or a text search, depending on the field; filtered columns are marked
  - [ ] **Sidebar:** facets beside the results, as in online shops, also for routes without columns such as grids of cards and Kanban boards
- [ ] Facets for both modes: the available values of a field with the number of matching records
  - [ ] Checkboxes for select values, references, tags and yes/no (several values of a field are alternatives, different fields narrow the result), ranges with minimum and maximum for numbers, prices and dates
  - [ ] Counts follow the other active filters, respect `visibleRecords`, and are computed in the database with one grouped query per field, never by loading records
  - [ ] Long value lists show the most frequent values first and can be searched and expanded; groups can be collapsed
  - [ ] Active filters as removable chips above the results with the total number, and a full-screen dialog instead of the sidebar or column filters on phones
  - [ ] Show it in the shop of Ridgeline, and measure it with `performance-test`
- [ ] Existing filter builder as an optional addition for complex rules, on all routes with several records (grid, Kanban, calendar, tree grid, story map, master-detail), not only `ListRoute`
- [ ] Inputs that match the field: date picker, number, yes/no, choice of select values, and a record picker for references instead of free text
- [ ] Only the operators that fit the field, and more of them: is empty, starts with, between, at least / at most, is one of, is none of
- [ ] Relative dates such as today, this week, last 30 days and overdue, and "me" for the signed-in user
- [ ] Combine rules with AND / OR in nested groups, and edit a rule without adding it again
- [ ] Filter by fields of related records, such as tasks whose project is archived, and by custom fields
- [ ] Shared links restore the filters when they are opened; so far they are only written to the URL
- [ ] Values that don't fit the field, such as text for a number, show a message instead of an error
- [ ] Saved filter presets (per-user or shared)
- [ ] Clickable chips in grids and Kanban cards that toggle a filter for that value
- [ ] API sorting and non-equality filter operators (matching `ComparisonRouteFilter`)

### Multi-Tenancy
- [ ] `JooqTenantDataStore` / `JpaTenantDataStore`: datastores bound to a tenant column of a shared database
  - [ ] Build on `visibleRecords` for reads, updates and deletions, set the tenant on insert, and never let an update move a record to another tenant
  - [ ] Fail when no tenant is known instead of returning the records of all tenants; background tasks name their tenant explicitly
  - [ ] Reject references to records of other tenants, and work together with workflows, REST, GraphQL and uploaded files
- [ ] Tenant in the URL as the first path segment, such as `/acme/customers/5`, for all routes, REST and GraphQL
  - [ ] `CurrentTenant` for the configuration, taken from the URL per browser tab, so that two tabs can show different tenants
  - [ ] The URL only selects the tenant: every request checks that the user or API key belongs to it, and unknown and foreign tenants get the same answer
  - [ ] Navigation, redirects after login, and links in emails and notifications keep the tenant; reserved names such as `login` and `api` can't be tenants
- [ ] Startup check that every datastore is either bound to a tenant or explicitly shared
- [ ] Roles and API keys per tenant, and switching between tenants for users who belong to several
- [ ] Show multi-tenancy in Slotwell: a tenant per business, each with its own public booking page, services, staff, settings and email templates; guests need no account, so the tenant comes from the URL alone

## Now — Adoption & Core Completeness

### Developer Experience & Distribution
- [ ] Publish releases to Maven Central (so consumers don't need a GitHub Packages token)

### Core UI
- [ ] `Avatar` columns: resolve avatar image from a referenced entity (e.g. `TASK.ASSIGNEE_ID` → `USER.AVATAR`) via batched `ReferenceLabels`

### Core Data & APIs
- [ ] API CORS configuration and per-key rate limiting

## Next — Power Features & Enterprise Readiness

### History
- [ ] Entity version snapshots with diff viewer and rollback

### Grids, Trees & Collections
- `ListCollectionFactory`
  - [ ] Inline / spreadsheet-style editing of collection rows
  - [ ] Drag-and-drop row reordering
  - [ ] Bulk actions on selected collection rows
  - [ ] In-collection search, filtering, and sorting
- `TreeGridRoute`
  - [ ] Inline node editing
  - [ ] Hierarchy breadcrumb bar for the selected node

### Security & Identity
- [ ] Optional stricter isolation for multi-tenancy with one schema or database per tenant, including Liquibase migrations for each
- [ ] OIDC JWT bearer authentication for REST & GraphQL APIs alongside API keys
- [ ] Hierarchical role inheritance
- [ ] Multi-factor authentication (MFA) for local accounts

### APIs, Events & Reporting
- [API versioning](api/README.md#api-versions)
  - [ ] Field-type changes and resource renames between versions
  - [ ] Per-API-key version usage statistics and deprecation response headers
- [ ] GraphQL reference traversal (nested related objects)
- Domain events & messaging
  - [ ] Emit plain Spring `ApplicationEvent`s from `core` on datastore writes and workflow transitions, shaped by [published resources](api/README.md) and API versions
  - [ ] Optional `events` module backed by **Spring Modulith Events** (transactional outbox via `event_publication` + broker externalizers for Kafka, RabbitMQ/AMQP, AWS SQS, JMS; alternative: Spring Cloud Stream binders)
  - [ ] Outgoing webhooks with retries and HMAC signatures
- [ ] Template-based PDF report export
- [ ] `ReportRoute` for parameterized and scheduled reports

### Mobile Notifications
- [ ] Push notifications to phones and desktops, even while the application is closed, through Vaadin's `flow-webpush` (needs an installable `@PWA`, HTTPS and VAPID keys; on iOS only after adding the application to the home screen)
  - [ ] Users turn them on per device; subscriptions are stored through a configured datastore and removed once they expire
  - [ ] Send the entries of the `NotificationPanel` as push messages too, translated for the recipient, with a link to the record
  - [ ] Slotwell: tell specialists on their phone when an appointment has been booked, moved or cancelled

### Performance & Accessibility
- [ ] DB-side sorting on JSON fields (and optional generated shadow columns)
- [ ] Automatic index recommendations in [performance-test](performance-test/README.md) for filter, search, and order columns
- [ ] Lazy-loaded form sections for very large forms
- [ ] WCAG 2.1 AA accessibility audit and fixes

## Later — Exploratory & Niche Integrations

- [ ] Opt-in [Model Context Protocol (MCP)](https://modelcontextprotocol.io) server module generating CRUD/search/workflow tools from published resources under caller permissions
- [ ] Experimental [WebMCP](https://github.com/webmachinelearning/webmcp) browser integration once the spec stabilizes
- [ ] GraphQL subscriptions for record and workflow changes
- [ ] SAML 2.0 authentication module
- [ ] LDAP / Active Directory authentication module
- [ ] Optional query result caching
- [ ] Smaller Vaadin production bundles (remove `optimizeBundle = false` once dynamic routes are registered for the scanner)
- [ ] White-label theming guide and starter token presets
- [ ] Per-user email and push notification preferences
- [ ] Feedback bubble: an optional floating button on every page where users send feedback, stored through a datastore of the application instead of an external service
  - [ ] Text, category and optional screenshot; page, user and application version are added automatically, and the user sees what is sent
  - [ ] Configured like the `NotificationPanel`; the feedback is handled with normal routes, such as a Kanban board with a `StateWorkflow`
- [ ] Ready-made non-DB `VortexCrudDataStore` adapters (in-memory, filesystem, REST)
