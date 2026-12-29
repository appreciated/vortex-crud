# vortex-crud JPA

Spring Data JPA backend for `vortex-crud` using entity annotations to declare UI field types.

Back to the [main README](../README.md). For a complete runnable example, see [examples/jpa-sqlite-example](../examples/jpa-sqlite-example).

## Annotation-Based Field Configuration

Unlike jOOQ (which lists fields in `JooqDataStoreConfig`), JPA field types are declared directly on entity fields via annotations, keeping UI metadata alongside the entity definition.

### Available Field Annotations

- **Basic Text**: `@TextField`, `@EmailField`, `@PasswordField`, `@TextAreaField`
- **Numeric**: `@IntegerNumberField`, `@DoubleNumberField`, `@BigDecimalNumberField`
- **Date & Time**: `@DateField`, `@DateTimePickerField`
- **Selection & Relations**: `@CheckboxField`, `@SelectField`, `@ReferenceField`, `@MultiSelectField`, `@MultiSelectValueField`
- **Media & Files**: `@ImageField`, `@VideoField`, `@PdfField`, `@FileField`
- **Rich Text & Identifiers**: `@MarkDownField`, `@NumericIdField`, `@StringIdField`

### Entity Example

```java
@Entity
public class Project {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @IntegerNumberField
    private Integer id;

    @TextField
    private String name;

    @TextAreaField
    private String description;

    @DateField
    private LocalDate endDate;

    @ReferenceField
    @ManyToOne
    private User owner;
}
```

### Configuration Example

```java
@Service
public class ExampleJpaConfiguration implements VortexCrudConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final ProjectRepository projectRepository;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;
    private final JpaFieldService fieldService;

    public ExampleJpaConfiguration(ProjectRepository projectRepository,
                                   JpaFieldAnnotationRegistryService annotationRegistryService,
                                   JpaFieldService fieldService) {
        this.projectRepository = projectRepository;
        this.annotationRegistryService = annotationRegistryService;
        this.fieldService = fieldService;
    }

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        var projectStore = new JpaRepositoryDataStore<>(projectRepository, annotationRegistryService);
        var projectsConfig = JpaDataStoreConfig.builder(projectRepository, projectStore)
                .withServices(fieldService, Map.of(projectStore.getModelClass(), projectStore))
                .build();

        var projectForm = JpaFormRoute.builder()
                .titleField("name")
                .fields(List.of(
                        JpaFormElement.builder("name", "route.projects.labels.name").build(),
                        JpaFormElement.builder("description", "route.projects.labels.description").build(),
                        JpaFormElement.builder("endDate", "route.projects.labels.end_date").build()
                ))
                .build();

        Map<String, RouteRenderer<?, ?, ?>> routes = Map.of(
                "projects-cards", JpaGridRoute.builder()
                        .defaultRoute(true)
                        .dataStoreConfig(projectsConfig)
                        .iconFactory(FACTORY::create)
                        .title("route.projects.title-cards")
                        .itemFactory(new CardFactory())
                        .titleField("name")
                        .descriptionField("description")
                        .writeRoles(List.of("manager", "admin"))
                        .form(projectForm)
                        .build()
        );

        return JpaApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("some_i18n")
                .routes(routes)
                .build();
    }
}
```

## Capabilities

- **Datastore**: `JpaRepositoryDataStore` supports pagination, filtering, lifecycle hooks, `guardFormUpdate` (lost-update protection), and atomic `CriteriaUpdate`-based `updateRecordByIdIfUnchanged` (conditional updates).
- **State Workflows**: Wrap a `JpaRepositoryDataStore` with `JpaWorkflowDataStore.of(store, "status", Task::getStatus, workflow, transactions)`. See [State Workflows](../core/README.md#state-workflows).
- **Record-Level Visibility**: Pass a `Specification<T>` to `JpaRepositoryDataStore` (the repository must also extend `JpaSpecificationExecutor<T>`):

```java
new JpaRepositoryDataStore<>(projectRepository, annotationRegistryService, new DataStoreHooks<>(),
        (project, query, builder) -> builder.equal(project.get("ownerId"), currentUserId()))
```

- **API Publishing**: Use `JpaApiResource` with property names to publish resources for REST and GraphQL — see [api/README.md](../api/README.md).
- **Tips**:
  - Set `spring.jpa.properties.hibernate.default_batch_fetch_size=50` so lists don't send one query per record for each relation.
  - With JPA on SQLite and `CalendarRoute`, add `?date_class=TEXT` to the JDBC URL so Hibernate stores dates/times as text rather than numbers, and have the repository extend `JpaSpecificationExecutor`.
