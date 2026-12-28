# AGENTS Instructions

## ⚠️ CRITICAL: This is vortex-crud, NOT vanilla Spring Boot!

### DO NOT:
- Create custom repository methods
- Create `@Service` classes for data access
- Use `@Transactional` for CRUD operations
- Create custom implementations like `UserDetailsService`

### DO:
- **Write through `VortexCrudDataStore`, always.** Hooks and workflows are enforced there.
- Read through `VortexCrudDataStore` in core and for simple lookups. Custom pages and dashboards may read with jOOQ or JPA directly when they need joins, sorting, search or aggregates. Direct reads skip datastore read hooks, so the page applies its own access rules. Never load a whole table to filter or sort it in Java.
- Do not add a general query API to core. Extend the datastore only when a core route needs it.
- Look at existing implementations: `FormRouteFactory`, `FormDialogFactory`, `SignUpView`
- **Use `RouteRenderer.dataStoreInstance()` or `DataStoreConfig.dataStoreInstance()` to get DataStores**
- Use `ReflectionService` for field access in generic framework code. Demo views with typed records can use generated accessors and continue to persist through `VortexCrudDataStore`.
- Use `VortexCrudTransactions` when writes to multiple configured datastores need to commit or roll back together. Enforce shared invariants with database constraints or conditional writes.
- Keep each workflow's transitions, checks, and actions in one `StateWorkflow` definition. Bind it to the state field in the configuration with `JooqWorkflowDataStore`, which enforces it on every update and drives the Kanban preview. Use `DynamicStateWorkflow` when transitions live in a table.
- Move demo code to core only if it is framework plumbing. Business rules that cannot be abstracted stay in the demo.
- For a standalone guest view with IAM enabled, use both `@AnonymousAllowed` and `Application.publicViews`. `hiddenInMenu` only controls navigation visibility.

---

## Key Pattern

```java
// Get DataStore from configuration
VortexCrudDataStore<FieldType, Object> dataStore = routeRenderer.dataStoreInstance();

// Create/save entities
Object entity = dataStore.newInstance();
// ... set values with reflectionService.setValue() ...
dataStore.insertRecord(entity);
```

---

## Common Pitfalls (Why Previous Agents Failed)

- Saw `UserRepository` exists → thought "I need to add methods to it" ❌
- Saw Spring Security → thought "I need a UserDetailsService" ❌
- Didn't look at `FormRouteFactory` to understand the data access pattern ❌
- Tried to create separate service classes instead of handling logic directly in Views ❌

**The framework is elegant once you understand it, but easy to get wrong coming from vanilla Spring Boot!**

### Golden Rule for New Features:
**Use Vortex CRUD views and factories for standard CRUD.** A demo workflow that coordinates multiple stores can use a plain Java application service to keep its business rules independent of the UI. The service writes through the configured `VortexCrudDataStore` instances.

---

## Demo assets

- In IAM-enabled demos, serve public branding assets from `src/main/resources/static/VAADIN/branding`. Verify that the stylesheet, logo, and Lucide SVGs render in the browser, including on guest pages.

## Task Completion Checklist

1. ✅ Write through VortexCrudDataStore (NOT custom repos/services)
2. ✅ Update examples (jpa-sqlite-example AND jooq-sqlite-example) if adding features
3. ✅ Keep `vaadin { optimizeBundle = false }` in Vaadin 25 app modules (dynamic routes are not visible to Vaadin's static bytecode route scanner)
4. ✅ Always leave a clean git working tree (commit changes when done)
5. ✅ Update AGENTS.md if you learned something universally valuable

## Texts

- When core shows a text by a fixed key, declare the key with `@UsesI18nKeys` on the configuration that leads to it. The startup check can't find it otherwise.
- Never hardcode visible texts in core. Code without a UI, such as datastores and workflows, rejects with `HookValidationException.ofKey` or `forFieldKey`, and the view translates the key.
- Every example has a `SmokeTest` that fails on missing texts through `ConfigurationI18nValidator.validateAndCollectErrors`. Add the text to every language of the example instead of relaxing the test.
