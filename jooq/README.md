# vortex-crud jOOQ

Type-safe jOOQ backend for `vortex-crud` using generated table and record classes.

Back to the [main README](../README.md). For a complete runnable example, see [examples/jooq-sqlite-example](../examples/jooq-sqlite-example).

## Configuration Example

```java
@Service
public class ExampleJooqConfiguration implements VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public ExampleJooqConfiguration(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        var projectsConfig = JooqDataStoreConfig.of(PROJECTS)
                .dataStoreInstance(new JooqDataStore<>(PROJECTS.getRecordType(), dsl))
                .fields(Map.of(
                        PROJECTS.ID, JooqNumericIdField.builder().build(),
                        PROJECTS.NAME, JooqTextField.builder().build(),
                        PROJECTS.DESCRIPTION, JooqTextAreaField.builder().build()
                ))
                .build();

        var projectForm = JooqFormRoute.builder()
                .titleField(PROJECTS.NAME)
                .fields(List.of(
                        JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").build()
                ))
                .build();

        Map<String, RouteRenderer<?, ?, ?>> routes = Map.of(
                "projects-cards", JooqGridRoute.builder()
                        .defaultRoute(true)
                        .dataStoreConfig(projectsConfig)
                        .iconFactory(FACTORY::create)
                        .title("route.projects.title-cards")
                        .itemFactory(new CardFactory())
                        .titleField(PROJECTS.NAME)
                        .descriptionField(PROJECTS.DESCRIPTION)
                        .writeRoles(List.of("manager", "admin"))
                        .form(projectForm)
                        .build()
        );

        return JooqApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("some_i18n")
                .routes(routes)
                .build();
    }
}
```

## Capabilities

- **Datastore**: `JooqDataStore` supports pagination, filtering, lifecycle hooks, `guardFormUpdate` (lost-update protection), and `updateRecordByIdIfUnchanged` (atomic conditional updates).
- **State Workflows**: Wrap a `JooqDataStore` with `JooqWorkflowDataStore.of(store, TASK.STATUS, workflow, transactions)`. See [State Workflows](../core/README.md#state-workflows).
- **Record-Level Visibility**: Pass a `Supplier<Condition>` to `JooqDataStore` so every read, update, and delete is scoped to the current user:

```java
new JooqDataStore<>(PROJECTS.getRecordType(), dsl, new DataStoreHooks<>(),
        () -> PROJECTS.OWNER_ID.eq(currentUserId()))
```

- **Lowercase Enums**: Use `LowerCaseEnumConverter` for enums stored in lowercase in the database (jOOQ's built-in `EnumConverter` reads lowercase values as empty).
- **API Publishing**: Use `JooqApiResource` to publish resources for REST and GraphQL — see [api/README.md](../api/README.md).
- **Schema Modeling**: `vortex-crud` does not impose a fixed schema; define your own tables (for example via Liquibase) and let jOOQ codegen generate the table/record classes.
