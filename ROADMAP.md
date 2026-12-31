# Roadmap

Back to the [main README](README.md).

`vortex-crud` prioritizes a solid, predictable core with equal **JPA** and **jOOQ** support over adding half-finished features. Each item below is scoped as a single, self-contained deliverable.

## Routes, Grids & Collections

- [ ] `TreeGridRoute`: inline node editing
- [ ] `TreeGridRoute`: hierarchy breadcrumb bar for the selected node
- [ ] `ListCollectionFactory`: inline / spreadsheet-style editing of collection rows
- [ ] `ListCollectionFactory`: drag-and-drop row reordering
- [ ] `ListCollectionFactory`: bulk actions on selected collection rows
- [ ] `ListCollectionFactory`: in-collection search, filtering, and sorting
- [ ] `Avatar` columns: resolve avatar image from a referenced entity (e.g. `TASK.ASSIGNEE_ID` → `USER.AVATAR`) via batched `ReferenceLabels`

## Filtering, Export & Reporting

- [ ] Saved filter presets (per-user or shared) on `ListRoute`
- [ ] Clickable chips in grids and Kanban cards that toggle a filter for that value
- [ ] Template-based PDF report export
- [ ] `ReportRoute` for parameterized and scheduled reports

## Security & Identity

- [ ] OIDC JWT bearer authentication for REST & GraphQL APIs alongside API keys
- [ ] API key expiration dates and per-key permission scopes
- [ ] Hierarchical role inheritance
- [ ] Multi-factor authentication (MFA) for local accounts
- [ ] SAML 2.0 authentication module
- [ ] LDAP / Active Directory authentication module

## REST, GraphQL & Integrations

- [ ] API sorting and non-equality filter operators (matching `ComparisonRouteFilter`)
- [ ] API versioning: field-type changes and resource renames between [API versions](api/README.md#api-versions)
- [ ] API versioning: per-API-key version usage statistics and deprecation response headers
- [ ] API CORS configuration and per-key rate limiting
- [ ] GraphQL reference traversal (nested related objects)
- [ ] GraphQL subscriptions for record and workflow changes
- [ ] Outbox-backed domain events (Kafka / RabbitMQ) shaped by [published resources](api/README.md) and API versions
- [ ] Outgoing webhooks with retries and HMAC signatures
- [ ] Opt-in [Model Context Protocol (MCP)](https://modelcontextprotocol.io) server module generating CRUD/search/workflow tools from published resources under caller permissions
- [ ] Experimental [WebMCP](https://github.com/webmachinelearning/webmcp) browser integration once the spec stabilizes

## History & Auditing

- [ ] Soft delete with trash view, restore action, and scheduled auto-purge
- [ ] Audit log (who, what, when, before/after diff) with retention policy and export
- [ ] Entity version snapshots with diff viewer and rollback

## Performance & Packaging

- [ ] DB-side sorting on JSON fields (and optional generated shadow columns)
- [ ] Automatic index recommendations in [performance-test](performance-test/README.md) for filter, search, and order columns
- [ ] Optional query result caching
- [ ] Lazy-loaded form sections for very large forms
- [ ] Smaller Vaadin production bundles (remove `optimizeBundle = false` once dynamic routes are registered for the scanner)

## UI/UX & Accessibility

- [ ] White-label theming guide and starter token presets
- [ ] Mobile and tablet layout polish across all route types
- [ ] WCAG 2.1 AA accessibility audit and fixes
- [ ] Per-user email and push notification preferences

## Developer Experience

- [ ] `Jooq*` / `Jpa*` syntactic-sugar builders for remaining route types (`CustomRoute`, `CustomViewFactoryRoute`, `MultiFormRoute`, `PageRoute`, `SearchRoute`)
- [ ] Configuration cookbook and Architecture Decision Records (ADRs)
- [ ] Ready-made non-DB `VortexCrudDataStore` adapters (in-memory, filesystem, REST)
- [ ] Split reusable test helpers (`OwnDatabase`, `ApiContract`, `SourceTexts`, `BaseUITest`) out of `ui-test-base` into a small published `vortex-crud-test` module
- [ ] Publish releases to Maven Central (so consumers don't need a GitHub Packages token)
