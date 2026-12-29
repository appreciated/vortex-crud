package com.github.appreciated.vortex_crud.jpa.service.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.jpa.service.JpaFieldAnnotationRegistryService;
import jakarta.persistence.Id;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.convert.QueryByExamplePredicateBuilder;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;

import java.time.LocalDateTime;
import java.util.stream.Collectors;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.*;

/**
 * Service for managing dynamic entities using an EntityManager.
 * Provides methods for CRUD operations and lazy loading data from the database.
 */

public class JpaRepositoryDataStore<ModelClass> implements VortexCrudDataStore<String, ModelClass> {

    private static final Logger LOGGER = LoggerFactory.getLogger(JpaRepositoryDataStore.class);

    private final JpaRepository<ModelClass, Object> repository;
    private final Class<ModelClass> repositoryModelClass;
    private final JpaFieldAnnotationRegistryService jpaFieldAnnotationRegistryService;
    private final Map<String, java.lang.reflect.Field> fields;
    private final java.lang.reflect.Field idField;
    private final DataStoreHooks<ModelClass> hooks;
    private final Specification<ModelClass> visibleRecords;

    public JpaRepositoryDataStore(JpaRepository<ModelClass, ?> repository,
                                  JpaFieldAnnotationRegistryService jpaFieldAnnotationRegistryService) {
        this(repository,jpaFieldAnnotationRegistryService,new DataStoreHooks<>());
    }

    public JpaRepositoryDataStore(JpaRepository<ModelClass, ?> repository,
                                  JpaFieldAnnotationRegistryService jpaFieldAnnotationRegistryService,
                                  DataStoreHooks<ModelClass> hooks) {
        this(repository, hooks, null, jpaFieldAnnotationRegistryService);
    }

    /**
     * @param visibleRecords filters all reads, updates and deletions, usually depending on the current user. It applies
     *                       wherever this datastore is used, so background tasks need their own datastore without it.
     */
    public <Repository extends JpaRepository<ModelClass, ?> & JpaSpecificationExecutor<ModelClass>> JpaRepositoryDataStore(
            Repository repository,
            JpaFieldAnnotationRegistryService jpaFieldAnnotationRegistryService,
            DataStoreHooks<ModelClass> hooks,
            Specification<ModelClass> visibleRecords) {
        this(repository, hooks, Objects.requireNonNull(visibleRecords, "visibleRecords"), jpaFieldAnnotationRegistryService);
    }

    @SuppressWarnings("unchecked")
    private JpaRepositoryDataStore(JpaRepository<ModelClass, ?> repository, DataStoreHooks<ModelClass> hooks,
                                   Specification<ModelClass> visibleRecords, JpaFieldAnnotationRegistryService jpaFieldAnnotationRegistryService) {
        this.visibleRecords = visibleRecords;
        this.repository = (JpaRepository<ModelClass, Object>) repository;
        this.repositoryModelClass = getEntityClass(repository);
        this.jpaFieldAnnotationRegistryService = jpaFieldAnnotationRegistryService;
        this.hooks = hooks; // Hooks are now optional
        this.fields = getModelFields();
        this.idField = findIdField(repositoryModelClass);
    }

    private Map<String, java.lang.reflect.Field> getModelFields() {
        Map<String, java.lang.reflect.Field> fieldMap = new HashMap<>();
        Class<?> currentClass = repositoryModelClass;
        while (currentClass != null && currentClass != Object.class) {
            for (java.lang.reflect.Field field : currentClass.getDeclaredFields()) {
                if ((jpaFieldAnnotationRegistryService.hasFieldAnnotation(field) || field.isAnnotationPresent(Id.class))
                    && !fieldMap.containsKey(field.getName())) {
                    fieldMap.put(field.getName(), field);
                }
            }
            currentClass = currentClass.getSuperclass();
        }
        return fieldMap;
    }

    public Class<ModelClass> getEntityClass(JpaRepository<?, ?> repository) {
        try {
            Class<?> repoInterfaceOpt = Arrays.stream(repository.getClass().getInterfaces())
                    .filter(i -> i.isInterface() && JpaRepository.class.isAssignableFrom(i))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Could not find JpaRepository interface in " + repository.getClass().getName()));

            return Arrays.stream(repoInterfaceOpt.getGenericInterfaces())
                    .filter(type -> type instanceof ParameterizedType)
                    .map(type -> (ParameterizedType) type)
                    .filter(paramType -> {
                        Type rawType = paramType.getRawType();
                        return rawType instanceof Class &&
                               JpaRepository.class.isAssignableFrom((Class<?>) rawType);
                    })
                    .map(paramType -> paramType.getActualTypeArguments()[0])
                    .filter(t -> t instanceof Class<?>)
                    .map(t -> (Class<ModelClass>) t)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Could not determine entity class from repository " + repository.getClass().getName() + ". For testing with mocks, use the constructor that accepts an explicit entity class."));
        } catch (Exception e) {
            throw new IllegalArgumentException("Error determining entity class from repository " + repository.getClass().getName() + ". For testing with mocks, use the constructor that accepts an explicit entity class.", e);
        }
    }

    @Transactional
    public Object insertRecord(ModelClass entity) {
        // Check if entity has an ID (for update case)
        Object id = null;
        try {
            java.lang.reflect.Field idField = findIdField(repositoryModelClass);
            if (idField != null) {
                idField.setAccessible(true);
                id = idField.get(entity);
            }
        } catch (IllegalAccessException e) {
            throw new RuntimeException("Error accessing ID field", e);
        }

        if (id != null) {
            // Fetch the current state of the entity
            Optional<ModelClass> existingEntityOpt = repository.findById(id);
            if (existingEntityOpt.isPresent()) {
                if (visibleRecords != null && getRecordById(id) == null) {
                    throw new IllegalArgumentException("There is no record to update that the current user can see");
                }
                ModelClass existingEntity = existingEntityOpt.get();

                // Update only non-relationship fields
                for (java.lang.reflect.Field field : repositoryModelClass.getDeclaredFields()) {
                    field.setAccessible(true);
                    // Skip ManyToMany and OneToMany fields
                    if (field.isAnnotationPresent(jakarta.persistence.ManyToMany.class) ||
                        field.isAnnotationPresent(jakarta.persistence.OneToMany.class)) {
                        try {
                            // Keep the original value for relationship fields
                            field.set(entity, field.get(existingEntity));
                        } catch (IllegalAccessException e) {
                            throw new RuntimeException("Error preserving relationship field: " + field.getName(), e);
                        }
                    }
                }

                if (hooks != null) hooks.beforeUpdates().forEach(hook -> hook.execute(entity));
                Object id1 = getId(repository.save(entity));
                if (hooks != null) hooks.afterUpdates().forEach(hook -> hook.execute(entity));
                return id1;
            }
        }

        // For new entities or if existing entity not found
        if (hooks != null) hooks.beforeCreates().forEach(hook -> hook.execute(entity));
        Object id1 = getId(repository.save(entity));
        if (hooks != null) hooks.afterCreates().forEach(hook -> hook.execute(entity));
        return id1;
    }

    private Object getId(ModelClass save) {
        try {
            idField.setAccessible(true);
            return idField.get(save);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Read (Select) records from a table with pagination for lazy loading.
     *
     * @param offset The starting position of the first result.
     * @param limit  The maximum number of results to return.
     * @return A list of records.
     */
    public List<ModelClass> getRecordsFromTable(int offset, int limit) {
        Pageable page = page(offset, limit, Sort.unsorted());
        return (visibleRecords == null ? repository.findAll(page) : filtered().findAll(visibleRecords, page)).getContent();
    }

    @Override
    public List<ModelClass> getRecordsFromTableWhereColumnEquals(String filterField, Object filterValue, int offset, int limit) {
        return getRecordsForFieldAndValueAndMatcher(
                filterField,
                filterValue,
                ExampleMatcher.matchingAny(),
                limit,
                offset
        );
    }

    @Override
    public List<ModelClass> getRecordsFromTableWhereColumnEqualsOrdered(String filterField,
                                                                        Object filterValue,
                                                                        String orderField,
                                                                        int offset,
                                                                        int limit) {
        Example<ModelClass> example = getExample(filterField, filterValue,
                ExampleMatcher.matchingAny());

        return find(example, page(offset, limit, Sort.by(orderField)));
    }

    @Override
    public List<ModelClass> getRecordsFromTableWhereColumnIn(String filterField, List<String> filterValues, int offset, int limit) {
        int end = (int) Math.min(Integer.MAX_VALUE, (long) offset + limit);
        Map<Object, ModelClass> records = new LinkedHashMap<>();
        for (String value : filterValues) {
            getRecordsFromTableWhereFiltersEqual(List.of(new StaticRouteFilter<>(filterField, value)), 0, end)
                    .forEach(record -> records.putIfAbsent(getId(record), record));
        }
        return records.values().stream().skip(offset).limit(limit).toList();
    }

    @Override
    public List<ModelClass> getRecordsFromTableWhereColumnLike(String filterField, Object filterValue, int offset, int limit) {
        return getRecordsForFieldAndValueAndMatcher(
                filterField,
                filterValue,
                ExampleMatcher.matchingAny().withIgnoreCase().withStringMatcher(ExampleMatcher.StringMatcher.CONTAINING),
                limit,
                offset
        );
    }

    private List<ModelClass> getRecordsForFieldAndValueAndMatcher(String filterField, Object filterValue, ExampleMatcher matcher, int limit, int offset) {
        Example<ModelClass> example = getExample(filterField, filterValue, matcher);
        return find(example, page(offset, limit, Sort.unsorted()));
    }

    private Example<ModelClass> getExample(String filterField, Object filterValue, ExampleMatcher matcher) {
        try {
            ModelClass probe = repositoryModelClass.getDeclaredConstructor().newInstance();
            java.lang.reflect.Field field = requireField(filterField);
            field.setAccessible(true);
            if (filterValue != null) {
                // Convert filterValue to the appropriate type if needed
                Object convertedValue = convertToFieldType(filterValue, field.getType());
                field.set(probe, convertedValue);
            }
            return Example.of(probe, matcher.withIgnorePaths(propertiesExcept(filterField, null)));
        } catch (InstantiationException | IllegalAccessException | NoSuchMethodException |
                 InvocationTargetException e) {
            throw new RuntimeException("Error creating example entity", e);
        }
    }

    /** Skipping an unknown filter field would match every record. */
    private java.lang.reflect.Field requireField(String name) {
        java.lang.reflect.Field field = org.springframework.util.ReflectionUtils.findField(repositoryModelClass, name);
        if (field == null) {
            throw new IllegalArgumentException("Cannot filter " + repositoryModelClass.getSimpleName() + " by unknown field '" + name + "'");
        }
        return field;
    }

    private Object convertToFieldType(Object value, Class<?> targetType) {
        if (value == null) {
            return null;
        }

        // If the value is already of the target type, return it
        if (targetType.isInstance(value)) {
            return value;
        }

        // Handle common type conversions
        if (targetType == String.class) {
            return value.toString();
        } else if (targetType == Integer.class || targetType == int.class) {
            if (value instanceof Number) {
                return ((Number) value).intValue();
            }
            return Integer.parseInt(value.toString());
        } else if (targetType == Long.class || targetType == long.class) {
            if (value instanceof Number) {
                return ((Number) value).longValue();
            }
            return Long.parseLong(value.toString());
        } else if (targetType == Double.class || targetType == double.class) {
            if (value instanceof Number) {
                return ((Number) value).doubleValue();
            }
            return Double.parseDouble(value.toString());
        } else if (targetType == Boolean.class || targetType == boolean.class) {
            if (value instanceof Boolean) {
                return value;
            }
            return Boolean.parseBoolean(value.toString());
        }

        // Handle entity relationships - if the target type is an entity class
        // and the value is a primitive or String, create an entity instance with its ID set
        if (targetType.isAnnotationPresent(jakarta.persistence.Entity.class)) {
            try {
                // Create a new instance of the entity
                Object entity = targetType.getDeclaredConstructor().newInstance();

                // Find the ID field
                java.lang.reflect.Field idField = findIdField(targetType);
                if (idField != null) {
                    idField.setAccessible(true);
                    // Convert the value to the ID field's type and set it
                    Object convertedId = convertToFieldType(value, idField.getType());
                    idField.set(entity, convertedId);
                    return entity;
                }
            } catch (InstantiationException | IllegalAccessException | NoSuchMethodException |
                     InvocationTargetException e) {
                // Other conversions may still work
                LOGGER.warn("Could not create an instance of {}", targetType.getName(), e);
            }
        }

        // For other types, try to find a constructor that takes the value's type
        try {
            if (value instanceof String) {
                return targetType.getDeclaredConstructor(String.class).newInstance(value);
            }
        } catch (NoSuchMethodException | InstantiationException | IllegalAccessException |
                 InvocationTargetException e) {
            // Ignore and try other methods
        }

        // If all else fails, return the original value and hope for the best
        return value;
    }

    /**
     * Read a specific record by ID.
     *
     * @param id The ID of the record to fetch.
     * @return The record or null if not found.
     */
    @Transactional(readOnly = true)
    public ModelClass getRecordById(Object id) {
        if (id == null) {
            return null;
        }
        if (visibleRecords == null) {
            return repository.findById(id).orElse(null);
        }
        return filtered().findOne(visibleRecords.and((record, query, builder) -> builder.equal(record.get(idField.getName()), id))).orElse(null);
    }

    @Override
    public Map<Object, ModelClass> getRecordsByIds(Collection<?> ids) {
        List<Object> parsed = ids.stream().map(id -> parseId(id.toString())).toList();
        List<ModelClass> records = visibleRecords == null ? repository.findAllById(parsed)
                : filtered().findAll(visibleRecords.and((record, query, builder) -> record.get(idField.getName()).in(parsed)));
        return records.stream().collect(Collectors.toMap(this::getId, record -> record));
    }

    /**
     * Update a record in the given table by ID.
     *
     * @param entity The entity to update.
     */
    @Transactional
    public void updateRecordById(ModelClass entity) {
        insertRecord(entity);
    }

    /**
     * Update a record in the given table by ID.
     * This method is provided for backward compatibility with tests.
     *
     * @param id     The ID of the record to update.
     * @param entity The entity with updated values.
     */
    @Transactional
    public void updateRecordById(Object id, ModelClass entity) {
        try {
            java.lang.reflect.Field idField = findIdField(repositoryModelClass);
            if (idField != null) {
                idField.setAccessible(true);
                // Set the ID on the entity
                idField.set(entity, convertToFieldType(id, idField.getType()));
            }
        } catch (IllegalAccessException e) {
            throw new RuntimeException("Error setting ID field", e);
        }

        insertRecord(entity);
    }

    /**
     * Delete a record from the table by ID.
     *
     * @param id The ID of the record to delete.
     */
    @Transactional
    public void deleteRecordById(Object id) {
        ModelClass entity = getRecordById(id);
        if (entity != null) {
            hooks.beforeDeletes().forEach(hook -> hook.execute(entity));
            repository.deleteById(id);
            hooks.afterDeletes().forEach(hook -> hook.execute(entity));
        }
    }

    public int count() {
        return (int) (visibleRecords == null ? repository.count() : filtered().count(visibleRecords));
    }

    @Override
    public int countWhereColumnLike(String filterField, String filterValue) {
        Example<ModelClass> example = getExample(
                filterField,
                filterValue,
                ExampleMatcher.matchingAny().withIgnoreCase().withStringMatcher(ExampleMatcher.StringMatcher.CONTAINING)
        );
        return count(example);
    }

    @Override
    public int countWhereFiltersEqual(java.util.List<RouteFilter<String>> filters) {
        if (hasFilterWithoutValue(filters)) {
            return 0;
        }
        ModelClass probe = newInstance();
        ExampleMatcher matcher = configureProbeAndMatcher(probe, ExampleMatcher.matchingAll(), null, null, filters);
        Example<ModelClass> example = Example.of(probe, matcher);
        return count(example, filters);
    }

    @Override
    public List<ModelClass> getRecordsFromTableWhereFiltersEqual(java.util.List<RouteFilter<String>> filters, int offset, int limit) {
        if (hasFilterWithoutValue(filters)) {
            return List.of();
        }
        ModelClass probe = newInstance();
        ExampleMatcher matcher = configureProbeAndMatcher(probe, ExampleMatcher.matchingAll(), null, null, filters);
        Example<ModelClass> example = Example.of(probe, matcher);
        return find(example, filters, page(offset, limit, Sort.unsorted()));
    }

    @Override
    public List<ModelClass> getRecordsFromTableWhereColumnLikeAndFiltersEqual(String searchField, Object searchValue, java.util.List<RouteFilter<String>> filters, int offset, int limit) {
        if (hasFilterWithoutValue(filters)) {
            return List.of();
        }
        ModelClass probe = newInstance();
        ExampleMatcher matcher = configureProbeAndMatcher(probe, ExampleMatcher.matchingAll(), searchField, searchValue, filters);
        Example<ModelClass> example = Example.of(probe, matcher);
        return find(example, filters, page(offset, limit, Sort.unsorted()));
    }

    @Override
    public int countWhereColumnLikeAndFiltersEqual(String searchField, String searchValue, java.util.List<RouteFilter<String>> filters) {
        if (hasFilterWithoutValue(filters)) {
            return 0;
        }
        ModelClass probe = newInstance();
        ExampleMatcher matcher = configureProbeAndMatcher(probe, ExampleMatcher.matchingAll(), searchField, searchValue, filters);
        Example<ModelClass> example = Example.of(probe, matcher);
        return count(example, filters);
    }

    @Override
    public List<ModelClass> getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(String searchField, Object searchValue, java.util.List<RouteFilter<String>> filters, String orderField, int offset, int limit) {
        if (hasFilterWithoutValue(filters)) {
            return List.of();
        }
        ModelClass probe = newInstance();
        ExampleMatcher matcher = configureProbeAndMatcher(probe, ExampleMatcher.matchingAll(), searchField, searchValue, filters);
        return find(Example.of(probe, matcher), filters, page(offset, limit, Sort.by(Sort.Order.asc(orderField).nullsLast())));
    }

    @Override
    public List<ModelClass> getLastRecordsWhereFiltersEqual(List<RouteFilter<String>> filters, String orderField, int limit) {
        if (hasFilterWithoutValue(filters)) {
            return List.of();
        }
        ModelClass probe = newInstance();
        ExampleMatcher matcher = configureProbeAndMatcher(probe, ExampleMatcher.matchingAll(), null, null, filters);
        Sort newestFirst = Sort.by(Sort.Order.desc(orderField).nullsLast(), Sort.Order.desc(idField.getName()));
        return find(Example.of(probe, matcher), filters, PageRequest.of(0, limit, newestFirst));
    }

    private List<ModelClass> find(Example<ModelClass> example, Pageable page) {
        return find(example, null, page);
    }

    private List<ModelClass> find(Example<ModelClass> example, List<RouteFilter<String>> filters, Pageable page) {
        Specification<ModelClass> conditions = conditions(filters);
        return (conditions == null ? repository.findAll(example, page) : filtered().findAll(and(conditions, example), page)).getContent();
    }

    private int count(Example<ModelClass> example) {
        return count(example, null);
    }

    private int count(Example<ModelClass> example, List<RouteFilter<String>> filters) {
        Specification<ModelClass> conditions = conditions(filters);
        return (int) (conditions == null ? repository.count(example) : filtered().count(and(conditions, example)));
    }

    private Specification<ModelClass> and(Specification<ModelClass> conditions, Example<ModelClass> example) {
        return conditions.and((record, query, builder) -> QueryByExamplePredicateBuilder.getPredicate(record, builder, example));
    }

    /** Everything a query by example can't express, or null if there is nothing like that. */
    private Specification<ModelClass> conditions(List<RouteFilter<String>> filters) {
        Specification<ModelClass> conditions = visibleRecords;
        for (RouteFilter<String> filter : filters == null ? List.<RouteFilter<String>>of() : filters) {
            if (filter instanceof PeriodRouteFilter<String> period) {
                Specification<ModelClass> within = (record, query, builder) -> within(period, record, builder);
                conditions = conditions == null ? within : conditions.and(within);
            }
        }
        return conditions;
    }

    private static Predicate within(PeriodRouteFilter<String> period, Path<?> record, CriteriaBuilder builder) {
        Predicate startsWithin = atLeast(record.get(period.field()), period.from(), builder);
        Predicate endsLater = period.endField() == null ? startsWithin : builder.or(
                atLeast(record.get(period.endField()), period.from(), builder),
                builder.and(record.get(period.endField()).isNull(), startsWithin));
        return builder.and(atMost(record.get(period.field()), period.to(), builder), endsLater);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Predicate atLeast(Path field, LocalDateTime time, CriteriaBuilder builder) {
        return builder.greaterThanOrEqualTo(field, (Comparable) PeriodRouteFilter.as(field.getJavaType(), time));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Predicate atMost(Path field, LocalDateTime time, CriteriaBuilder builder) {
        return builder.lessThanOrEqualTo(field, (Comparable) PeriodRouteFilter.as(field.getJavaType(), time));
    }

    @SuppressWarnings("unchecked")
    private JpaSpecificationExecutor<ModelClass> filtered() {
        if (!(repository instanceof JpaSpecificationExecutor<?>)) {
            throw new IllegalStateException("The repository of " + repositoryModelClass.getSimpleName()
                    + " has to extend JpaSpecificationExecutor to be shown in a calendar");
        }
        return (JpaSpecificationExecutor<ModelClass>) repository;
    }

    /** Always sorted by the ID in the end. Otherwise records could be missing or appear twice when paging. */
    /** Starts at any record. Spring Data only knows offsets that are multiples of the limit. */
    private Pageable page(int offset, int limit, Sort order) {
        return new PageRequest(offset / limit, limit, order.and(Sort.by(idField.getName()))) {
            @Override
            public long getOffset() {
                return offset;
            }
        };
    }

    /** Query by example skips null values, so such a filter would match every record. */
    private boolean hasFilterWithoutValue(List<RouteFilter<String>> filters) {
        return filters != null && filters.stream().anyMatch(filter -> filter.value() == null);
    }

    /** Only the search ignores the case. Comparing equal values that way could not use an index. */
    private ExampleMatcher configureProbeAndMatcher(ModelClass probe, ExampleMatcher matcher, String searchField, Object searchValue, java.util.List<RouteFilter<String>> filters) {
        try {
            if (searchField != null) {
                java.lang.reflect.Field searchF = requireField(searchField);
                searchF.setAccessible(true);
                if (searchValue != null) {
                    searchF.set(probe, convertToFieldType(searchValue, searchF.getType()));
                    matcher = matcher.withMatcher(searchField, ExampleMatcher.GenericPropertyMatchers.contains().ignoreCase());
                }
            }
            if (filters != null) {
                for (RouteFilter<String> filter : filters) {
                    if (filter instanceof PeriodRouteFilter<?>) {
                        continue;
                    }
                    java.lang.reflect.Field field = requireField(filter.field());
                    field.setAccessible(true);
                    field.set(probe, convertToFieldType(filter.value(), field.getType()));
                    var propertyMatcher = filter instanceof ContainsRouteFilter<?>
                            ? ExampleMatcher.GenericPropertyMatchers.contains().ignoreCase()
                            : ExampleMatcher.GenericPropertyMatchers.exact();
                    matcher = matcher.withMatcher(filter.field(), propertyMatcher);
                }
            }
            return matcher.withIgnorePaths(propertiesExcept(searchField, filters));
        } catch (Exception e) {
            throw new RuntimeException("Error configuring probe", e);
        }
    }

    /** Primitive and preset properties of the probe are never null and would otherwise affect the result. */
    private String[] propertiesExcept(String searchField, List<RouteFilter<String>> filters) {
        Set<String> searched = new HashSet<>();
        searched.add(searchField);
        if (filters != null) {
            filters.stream().filter(filter -> !(filter instanceof PeriodRouteFilter<?>)).forEach(filter -> searched.add(filter.field()));
        }
        Set<String> names = propertyNames(getModelClass());
        names.removeAll(searched);
        searched.stream().filter(Objects::nonNull).forEach(name -> names.addAll(propertiesOfReferenceExceptId(name)));
        return names.toArray(String[]::new);
    }

    /** Records are referenced by their ID alone. */
    private Set<String> propertiesOfReferenceExceptId(String name) {
        Class<?> type = requireField(name).getType();
        if (!type.isAnnotationPresent(jakarta.persistence.Entity.class)) {
            return Set.of();
        }
        Set<String> names = propertyNames(type);
        names.remove(findIdField(type).getName());
        return names.stream().map(property -> name + "." + property).collect(Collectors.toSet());
    }

    private static Set<String> propertyNames(Class<?> entity) {
        Set<String> names = new HashSet<>();
        for (Class<?> type = entity; type != null && type != Object.class; type = type.getSuperclass()) {
            for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                names.add(field.getName());
            }
        }
        return names;
    }

    @Override
    public String getIdField() {
        return idField.getName();
    }

    @Override
    public Object parseId(String id) {
        return convertToFieldType(id, idField.getType());
    }

    /** Within a request or transaction the entity is managed, so repeated reads return the changed instance. */
    @Override
    public ModelClass copyForUpdate(ModelClass entity) {
        ModelClass copy = newInstance();
        org.springframework.beans.BeanUtils.copyProperties(entity, copy);
        return copy;
    }

    public Collection<java.lang.reflect.Field> getFields() {
        return fields.values();
    }

    public Class<ModelClass> getModelClass() {
        return this.repositoryModelClass;
    }

    /**
     * Find the ID field in the given entity class.
     *
     * @param entityClass The entity class to search in.
     * @return The ID field, or null if not found.
     */
    private java.lang.reflect.Field findIdField(Class<?> entityClass) {
        Class<?> currentClass = entityClass;
        while (currentClass != null && currentClass != Object.class) {
            for (java.lang.reflect.Field field : currentClass.getDeclaredFields()) {
                if (field.isAnnotationPresent(Id.class)) {
                    return field;
                }
            }
            currentClass = currentClass.getSuperclass();
        }
        return null;
    }

    @Override
    @Transactional
    public void updateRecord(ModelClass entity) {
        insertRecord(entity);
    }

    @Override
    @Transactional
    public void deleteRecord(ModelClass entity) {
        deleteRecordById(getId(entity));
    }

    @Override
    public ModelClass newInstance() {
        try {
            return repositoryModelClass.getDeclaredConstructor().newInstance();
        } catch (InstantiationException | IllegalAccessException | NoSuchMethodException |
                 InvocationTargetException e) {
            throw new RuntimeException("Error creating new instance of " + repositoryModelClass.getName(), e);
        }
    }
}
