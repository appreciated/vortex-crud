# Vortex Forge JPA

Spring Data JPA backend for Vortex Forge using entity annotations to declare UI field types.

Back to the [main README](../README.md). Full runnable reference: [examples/jpa-sqlite-example](../examples/jpa-sqlite-example).

## Entity Field Annotations

Field types are declared directly on JPA entity fields and discovered automatically by `JpaFieldService`:

- **Text**: `@TextField`, `@EmailField`, `@PasswordField`, `@TextAreaField`, `@MarkDownField`
- **Numeric**: `@IntegerNumberField`, `@DoubleNumberField`, `@BigDecimalNumberField`
- **Date/Time**: `@DateField`, `@DateTimePickerField` (`moment = true` shows timestamps in the browser's time zone)
- **Selection & Relations**: `@CheckboxField`, `@SelectField`, `@ReferenceField`, `@MultiSelectField`, `@MultiSelectValueField`
- **Media & IDs**: `@ImageField`, `@VideoField`, `@PdfField`, `@FileField`, `@NumericIdField`, `@StringIdField`

```java
@Entity
public class Project {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @NumericIdField
    private Integer id;
    @TextField private String name;
    @TextAreaField private String description;
    @DateField private LocalDate endDate;
    @ReferenceField @ManyToOne private User owner;
}
```

## Configuration Example

```java
@Service
public class ExampleJpaConfiguration implements VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    private final ProjectRepository projectRepository;
    private final JpaFieldAnnotationRegistryService annotations;
    private final JpaFieldService fieldService;

    // constructor...

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        var store = new JpaRepositoryDataStore<>(projectRepository, annotations);
        var config = JpaDataStoreConfig.builder(projectRepository, store)
                .withServices(fieldService, Map.of(store.getModelClass(), store))
                .build();

        var form = JpaFormRoute.builder()
                .titleField("name")
                .fields(List.of(JpaFormElement.builder("name", "route.projects.labels.name").build()))
                .build();

        return JpaApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("some_i18n")
                .routes(Map.of("projects", JpaGridRoute.builder()
                        .defaultRoute(true)
                        .dataStoreConfig(config)
                        .title("route.projects.title-cards")
                        .itemFactory(new CardFactory())
                        .titleField("name")
                        .writeRoles(List.of("manager", "admin"))
                        .form(form)
                        .build()))
                .build();
    }
}
```

## Key Features & Notes

- **Datastore**: `JpaRepositoryDataStore` supports pagination, filtering, hooks, `guardFormUpdate` (lost-update protection), and atomic `CriteriaUpdate`-based `updateRecordByIdIfUnchanged`.
- **State Workflows**: `JpaWorkflowDataStore.of(store, "status", Task::getStatus, workflow, transactions)` (see [State Workflows](../core/README.md#state-workflows)).
- **Record-Level Visibility**: Pass a `Specification<T>` (repository must extend `JpaSpecificationExecutor<T>`):
  ```java
  new JpaRepositoryDataStore<>(projectRepository, annotations, new DataStoreHooks<>(),
          (project, query, builder) -> builder.equal(project.get("ownerId"), currentUserId()))
  ```
- **APIs**: Publish resources with `JpaApiResource` and property names (see [api/README.md](../api/README.md)).
- **Tips**:
  - Set `spring.jpa.properties.hibernate.default_batch_fetch_size=50` to avoid N+1 relation queries in lists.
  - For `CalendarRoute` and filters on dates with SQLite, add `?date_class=TEXT` to the JDBC URL so dates/times are stored as text.
