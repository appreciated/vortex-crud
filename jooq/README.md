# vortex-crud jOOQ

Type-safe jOOQ backend for `vortex-crud` using generated table and record classes.

Back to the [main README](../README.md). Full runnable reference: [examples/jooq-sqlite-example](../examples/jooq-sqlite-example).

## Configuration Example

```java
@Service
public class ExampleJooqConfiguration implements VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    private final DSLContext dsl;

    public ExampleJooqConfiguration(DSLContext dsl) { this.dsl = dsl; }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        var projectsConfig = JooqDataStoreConfig.of(PROJECTS)
                .dataStoreInstance(new JooqDataStore<>(PROJECTS.getRecordType(), dsl))
                .fields(Map.of(
                        PROJECTS.ID, JooqNumericIdField.builder().build(),
                        PROJECTS.NAME, JooqTextField.builder().build(),
                        PROJECTS.DESCRIPTION, JooqTextAreaField.builder().build()))
                .build();

        var projectForm = JooqFormRoute.builder()
                .titleField(PROJECTS.NAME)
                .fields(List.of(JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").build()))
                .build();

        return JooqApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("some_i18n")
                .routes(Map.of("projects", JooqGridRoute.builder()
                        .defaultRoute(true)
                        .dataStoreConfig(projectsConfig)
                        .title("route.projects.title-cards")
                        .itemFactory(new CardFactory())
                        .titleField(PROJECTS.NAME)
                        .writeRoles(List.of("manager", "admin"))
                        .form(projectForm)
                        .build()))
                .build();
    }
}
```

## Key Features & Notes

- **Datastore**: `JooqDataStore` supports pagination, filtering, hooks, `guardFormUpdate` (lost-update protection), and atomic `updateRecordByIdIfUnchanged`.
- **State Workflows**: `JooqWorkflowDataStore.of(store, TASK.STATUS, workflow, transactions)` — see [State Workflows](../core/README.md#state-workflows).
- **Record-Level Visibility**: Pass a `Supplier<Condition>` to `JooqDataStore` so all reads, updates, and deletes are scoped:
  ```java
  new JooqDataStore<>(PROJECTS.getRecordType(), dsl, new DataStoreHooks<>(),
          () -> PROJECTS.OWNER_ID.eq(currentUserId()))
  ```
- **Lowercase Enums**: Use `LowerCaseEnumConverter` when enums are stored in lowercase (jOOQ's built-in `EnumConverter` reads lowercase values as empty).
- **APIs**: Publish resources with `JooqApiResource` — see [api/README.md](../api/README.md).
- **Schema**: Define your own tables (e.g. Liquibase) and run jOOQ codegen; `vortex-crud` imposes no fixed schema.
