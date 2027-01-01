# Roadmap

Back to the [main README](README.md).

Vortex Forge prioritizes a solid, predictable core with equal **JPA** and **jOOQ** support over adding half-finished features. Items are ordered by priority (**Now → Next → Later**) and scoped as single, self-contained deliverables.

## Now — Foundations for Large Applications

These come first and in this order. Large applications often need them.

### History, Trash & API Permissions
`AuditLog` records who changed what, and `withTrash` keeps deleted records. See the [cookbook](docs/COOKBOOK.md#record-who-changed-what).
- [ ] Retention policy and export for the audit log, and a list of all changes across records
- [ ] Record changes of many-to-many associations
- [ ] API key expiration dates and per-key permission scopes

### Filtering
Lists already have a filter bar (`filterBuilderEnabled`) with suitable inputs, counts, removable chips and shareable links. Everything below builds on its filter model.
- [ ] Two more modes, chosen per route, with the same inputs
  - [ ] **In the table:** a filter per column in its header, replacing the text inputs of `filterableColumns`; filtered columns are marked
  - [ ] **Sidebar:** facets beside the results, as in online shops, also for routes without columns such as grids of cards and Kanban boards; a full-screen dialog on phones
  - [ ] Show the sidebar in the shop of Ridgeline, and measure it with `performance-test`
- [ ] The filter bar on all routes with several records (grid, Kanban, calendar, tree grid, story map, master-detail), not only `ListRoute`. Until then, calendars have `filterToggle` for quick filters
- [ ] Filter by tags and other values in a table of their own
- [ ] Search all values of a field in the database, not only the 300 most frequent ones
- [ ] "Me" for the signed-in user, and is none of
- [ ] Combine rules with AND / OR in nested groups as an advanced option
- [ ] Filter by fields of related records, such as tasks whose project is archived, and by custom fields
- [ ] Saved filter presets (per-user or shared)
- [ ] Clickable chips in grids and Kanban cards that toggle a filter for that value
- [ ] API sorting and non-equality filter operators (matching `ComparisonRouteFilter`)

### Multi-Tenancy
`JooqTenantDataStore` and `JpaTenantDataStore` bind datastores to a tenant column of a shared database. Slotwell shows multi-tenancy with them.
- [ ] Tenants for datastores with workflows and for uploaded files
- [ ] Tenant in the URL as the first path segment, such as `/acme/customers/5`, for all routes, REST and GraphQL
  - [ ] `CurrentTenant` for the configuration, taken from the URL per browser tab, so that two tabs can show different tenants
  - [ ] The URL only selects the tenant: every request checks that the user or API key belongs to it, and unknown and foreign tenants get the same answer
  - [ ] Navigation, redirects after login, and links in emails and notifications keep the tenant; reserved names such as `login` and `api` can't be tenants
- [ ] Startup check that every datastore is either bound to a tenant or explicitly shared
- [ ] Roles per tenant, and switching between tenants for users who belong to several

## Now — Adoption & Core Completeness

### Developer Experience & Distribution
- [ ] Publish releases to Maven Central (so consumers don't need a GitHub Packages token)

### Core UI
- [ ] More polished many-to-many fields, with several looks chosen per field like the `listFactory` of a collection
  - [ ] **Chips:** the connected records as removable chips, with an input beside them to add more
  - [ ] **Checklist:** all options with checkboxes, for short lists such as the services of a person
  - [ ] **Cards:** title, description and image of each record, for records that need more explanation
  - [ ] **Two lists:** available and connected records side by side with a search, for long lists
  - [ ] Labels with formatted values instead of `Follow-up Meeting,30`, and a title that names what is connected
- [ ] `Avatar` columns: resolve avatar image from a referenced entity (e.g. `TASK.ASSIGNEE_ID` → `USER.AVATAR`) via batched `ReferenceLabels`

### Core Data & APIs
- [ ] API CORS configuration and per-key rate limiting

## Next — Power Features & Enterprise Readiness

### History
- [ ] Roll a record back to an earlier state from its history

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
- [ ] Forms that users change at runtime, building on `DynamicFieldsConfiguration`
  - [ ] Layout stored in a table, optionally per tenant: reorder, hide, rename and group all fields, including those configured in Java. Java still decides which fields exist, their validation and permissions, and required fields can't be hidden
- [ ] `QuestionnaireRoute` for surveys, applications and checklists, not for core data
  - [ ] Users build the questionnaire themselves: questions with the types of `DynamicFieldsConfiguration`, sections, required answers, and questions that depend on earlier answers
  - [ ] One route to edit questionnaires, one to fill them in step by step, also for guests through `publicAccess`, and one for the answers with an evaluation per question
  - [ ] Answers are stored as JSON with the version of the questionnaire they belong to, so later changes don't distort them
  - [ ] Slotwell: an intake form per company that guests fill in when booking
- [ ] Ready-made non-DB `VortexDataStore` adapters (in-memory, filesystem, REST)
