package com.github.appreciated.vortex_forge.jpa.service.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.config.model.RecordChange;
import com.github.appreciated.vortex_forge.core.config.model.RecordHistory;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.JsonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.OrRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_forge.core.entity.data_store.TrashSupport;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.EntityManager;
import jakarta.persistence.FlushModeType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Transient;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.convert.QueryByExamplePredicateBuilder;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaUpdate;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.hibernate.Session;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import java.lang.reflect.Modifier;

import java.time.LocalDateTime;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.*;

/**
 * Service for managing dynamic entities using an EntityManager.
 * Provides methods for CRUD operations and lazy loading data from the database.
 */

public class JpaRepositoryDataStore<ModelClass> implements VortexDataStore<String, ModelClass> {

    private static final Logger LOGGER = LoggerFactory.getLogger(JpaRepositoryDataStore.class);

    private final JpaRepository<ModelClass, Object> repository;
    private final Class<ModelClass> repositoryModelClass;
    private final JpaFieldAnnotationRegistryService jpaFieldAnnotationRegistryService;
    private final Map<String, java.lang.reflect.Field> fields;
    private final List<java.lang.reflect.Field> updatableFields;
    private final Set<String> updatableFieldNames;
    private final java.lang.reflect.Field idField;
    private final DataStoreHooks<ModelClass> hooks;
    private final Specification<ModelClass> visibleRecords;
    /** The same with deleted records, if this datastore keeps them. */
    private final Specification<ModelClass> visibleWithDeleted;
    private final java.lang.reflect.Field deletedField;
    private final boolean inTrash;

    public JpaRepositoryDataStore(JpaRepository<ModelClass, ?> repository,
                                  JpaFieldAnnotationRegistryService jpaFieldAnnotationRegistryService) {
        this(repository,jpaFieldAnnotationRegistryService,new DataStoreHooks<>());
    }

    public JpaRepositoryDataStore(JpaRepository<ModelClass, ?> repository,
                                  JpaFieldAnnotationRegistryService jpaFieldAnnotationRegistryService,
                                  DataStoreHooks<ModelClass> hooks) {
        this(repository, hooks, null, jpaFieldAnnotationRegistryService, null, false);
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
        this(repository, hooks, Objects.requireNonNull(visibleRecords, "visibleRecords"), jpaFieldAnnotationRegistryService, null, false);
    }

    @SuppressWarnings("unchecked")
    private JpaRepositoryDataStore(JpaRepository<ModelClass, ?> repository, DataStoreHooks<ModelClass> hooks,
                                   Specification<ModelClass> visibleRecords, JpaFieldAnnotationRegistryService jpaFieldAnnotationRegistryService,
                                   String deletedProperty, boolean inTrash) {
        this.visibleWithDeleted = visibleRecords;
        this.inTrash = inTrash;
        this.repository = (JpaRepository<ModelClass, Object>) repository;
        this.repositoryModelClass = getEntityClass(repository);
        this.jpaFieldAnnotationRegistryService = jpaFieldAnnotationRegistryService;
        this.hooks = hooks;
        this.fields = getModelFields();
        this.updatableFields = findUpdatableFields();
        this.updatableFieldNames = this.updatableFields.stream()
                .map(java.lang.reflect.Field::getName)
                .collect(Collectors.toUnmodifiableSet());
        this.idField = findIdField(repositoryModelClass);
        this.deletedField = deletedProperty == null ? null : updatableFields.stream()
                .filter(field -> field.getName().equals(deletedProperty) && field.getType() == LocalDateTime.class)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("The trash needs the LocalDateTime '" + deletedProperty + "' in " + repositoryModelClass.getSimpleName()));
        if (deletedProperty == null) {
            this.visibleRecords = visibleRecords;
        } else {
            Specification<ModelClass> deleted = (record, query, builder) -> inTrash
                    ? record.get(deletedProperty).isNotNull() : record.get(deletedProperty).isNull();
            this.visibleRecords = visibleRecords == null ? deleted : visibleRecords.and(deleted);
        }
    }

    /**
     * Returns this datastore with a trash. Deleting a record then only sets the given property, and all reads leave out
     * records that have it set. {@link #trash()} finds them. Queries that read directly have to leave them out
     * themselves, and unique constraints still apply to them.
     *
     * @param deletedProperty a {@code LocalDateTime} with the time of the deletion, null for all other records
     */
    public JpaRepositoryDataStore<ModelClass> withTrash(String deletedProperty) {
        return new JpaRepositoryDataStore<>(repository, hooks, visibleWithDeleted, jpaFieldAnnotationRegistryService,
                Objects.requireNonNull(deletedProperty, "deletedProperty"), false);
    }

    @Override
    public JpaRepositoryDataStore<ModelClass> trash() {
        if (deletedField == null) {
            throw new UnsupportedOperationException("The datastore of " + repositoryModelClass.getSimpleName() + " deletes records right away. Use withTrash to keep them");
        }
        return new JpaRepositoryDataStore<>(repository, hooks, visibleWithDeleted, jpaFieldAnnotationRegistryService, deletedField.getName(), true);
    }

    @Override
    public boolean hasTrash() {
        return deletedField != null && !inTrash;
    }

    @Override
    public boolean isTrash() {
        return inTrash;
    }

    @Override
    public void restoreRecord(ModelClass entity) {
        restoreRecordById(getId(entity));
    }

    @Override
    public void restoreRecordById(Object id) {
        if (!inTrash) {
            throw new UnsupportedOperationException("Only records in the trash can be restored");
        }
        inTransaction(() -> {
            ModelClass entity = getRecordById(id);
            if (entity != null) {
                Map<String, Object> before = storedValues(entity);
                setDeleted(entity, null);
                hooks.beforeUpdates().forEach(hook -> hook.execute(entity));
                repository.saveAndFlush(entity);
                hooks.afterUpdates().forEach(hook -> hook.execute(entity));
                changed(RecordChange.Type.RESTORED, id, entity, before);
            }
            return null;
        });
    }

    @Override
    public int purge(LocalDateTime deletedBefore) {
        if (!inTrash) {
            throw new UnsupportedOperationException("Only records in the trash can be purged");
        }
        List<Object> ids = filtered().findAll(visibleRecords.and((record, query, builder) ->
                builder.lessThan(record.get(deletedField.getName()), deletedBefore))).stream().map(this::getId).toList();
        return TrashSupport.deleteEach(ids, this::deleteRecordById);
    }

    private void setDeleted(ModelClass entity, LocalDateTime time) {
        try {
            deletedField.set(entity, time);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot write field '" + deletedField.getName() + "' on " + repositoryModelClass.getSimpleName(), e);
        }
    }

    private void requireNotInTrash() {
        if (inTrash) {
            throw new UnsupportedOperationException("Records in the trash can only be restored or deleted");
        }
    }

    @Override
    public RecordHistory<ModelClass> history() {
        return hooks == null ? null : hooks.history();
    }

    private boolean isObserved() {
        return hooks != null && !hooks.afterChanges().isEmpty();
    }

    /** The values Hibernate has loaded, because the managed entity itself may already have changed. */
    private Map<String, Object> storedValues(ModelClass managed) {
        if (!isObserved() || managed == null) {
            return Map.of();
        }
        return JpaRecordSnapshot.loaded(jpaFieldAnnotationRegistryService.entityManager(), repositoryModelClass, managed);
    }

    private void changed(RecordChange.Type type, Object id, ModelClass entity, Map<String, Object> before) {
        if (!isObserved()) {
            return;
        }
        EntityManager entityManager = jpaFieldAnnotationRegistryService.entityManager();
        ModelClass stored = entityManager.find(repositoryModelClass, id);
        if (stored != null) {
            // The database may round values or fill in defaults
            entityManager.refresh(stored);
        }
        hooks.changed(new RecordChange<>(type, id, entity, before,
                stored == null ? Map.of() : JpaRecordSnapshot.values(repositoryModelClass, stored)));
    }

    private List<java.lang.reflect.Field> findUpdatableFields() {
        List<java.lang.reflect.Field> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Class<?> type = repositoryModelClass; type != null && type != Object.class; type = type.getSuperclass()) {
            for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                if (seen.contains(field.getName()) || !isUpdatableField(field)) {
                    continue;
                }
                seen.add(field.getName());
                field.setAccessible(true);
                result.add(field);
            }
        }
        return List.copyOf(result);
    }

    private static boolean isUpdatableField(java.lang.reflect.Field field) {
        return !Modifier.isStatic(field.getModifiers())
                && !Modifier.isTransient(field.getModifiers())
                && !field.isSynthetic()
                && !field.isAnnotationPresent(Id.class)
                && !field.isAnnotationPresent(EmbeddedId.class)
                && !field.isAnnotationPresent(Transient.class)
                && !field.isAnnotationPresent(OneToMany.class)
                && !field.isAnnotationPresent(ManyToMany.class);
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

    public Object insertRecord(ModelClass entity) {
        requireNotInTrash();
        Object givenId = getId(entity);
        try {
            return inTransaction(() -> save(entity));
        } catch (RuntimeException failure) {
            if (givenId == null) {
                // The record doesn't exist, so a form that keeps it has to create it again
                clearId(entity);
            }
            throw failure;
        }
    }

    /** Hooks and the write are saved together or not at all. */
    private <T> T inTransaction(Supplier<T> operation) {
        PlatformTransactionManager transactionManager = jpaFieldAnnotationRegistryService.transactionManager();
        return transactionManager == null ? operation.get()
                : new TransactionTemplate(transactionManager).execute(status -> operation.get());
    }

    private void clearId(ModelClass entity) {
        if (idField == null || idField.getType().isPrimitive()) {
            return;
        }
        try {
            idField.setAccessible(true);
            idField.set(entity, null);
        } catch (IllegalAccessException e) {
            throw new RuntimeException("Error accessing ID field", e);
        }
    }

    private Object save(ModelClass entity) {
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
            Optional<ModelClass> existingEntityOpt = repository.findById(id);
            if (existingEntityOpt.isPresent()) {
                // Before any query, because Hibernate writes changes of managed entities first
                Map<String, Object> before = storedValues(existingEntityOpt.get());
                if (visibleRecords != null && getRecordById(id) == null) {
                    throw new IllegalArgumentException("There is no record to update that the current user can see");
                }
                ModelClass existingEntity = existingEntityOpt.get();

                for (java.lang.reflect.Field field : repositoryModelClass.getDeclaredFields()) {
                    field.setAccessible(true);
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
                Object id1 = getId(repository.saveAndFlush(entity));
                if (hooks != null) hooks.afterUpdates().forEach(hook -> hook.execute(entity));
                changed(RecordChange.Type.UPDATED, id1, entity, before);
                return id1;
            }
        }

        // For new entities or if existing entity not found
        if (hooks != null) hooks.beforeCreates().forEach(hook -> hook.execute(entity));
        Object id1 = getId(repository.saveAndFlush(entity));
        if (hooks != null) hooks.afterCreates().forEach(hook -> hook.execute(entity));
        changed(RecordChange.Type.CREATED, id1, entity, Map.of());
        return id1;
    }

    public Object getId(ModelClass save) {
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

        if (targetType.isInstance(value)) {
            return value;
        }

        if (value instanceof LocalDateTime time && (java.time.temporal.Temporal.class.isAssignableFrom(targetType) || Date.class.isAssignableFrom(targetType))) {
            return PeriodRouteFilter.as(targetType, time);
        }
        if (targetType.isEnum()) {
            return Arrays.stream(targetType.getEnumConstants())
                    .filter(constant -> ((Enum<?>) constant).name().equalsIgnoreCase(value.toString()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(value + " is not a " + targetType.getSimpleName()));
        }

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
                Object entity = targetType.getDeclaredConstructor().newInstance();

                java.lang.reflect.Field idField = findIdField(targetType);
                if (idField != null) {
                    idField.setAccessible(true);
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
        }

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

    @Override
    public Runnable guardFormUpdate(ModelClass entity, VortexTransactions transactions, Runnable update) {
        Object id = getId(entity);
        var original = JpaRecordSnapshot.of(repositoryModelClass, entity);
        return () -> transactions.updateFormRecord(() -> {
            ModelClass current = getRecordById(id);
            return current != null && original.equals(JpaRecordSnapshot.of(repositoryModelClass, current));
        }, update);
    }

    @Override
    public boolean supportsConditionalUpdate(String field) {
        return field != null
                && idField != null
                && jpaFieldAnnotationRegistryService.entityManager() != null
                && jpaFieldAnnotationRegistryService.transactionManager() != null
                && updatableFieldNames.contains(field);
    }

    @Override
    public boolean updateRecordByIdIfUnchanged(ModelClass entity, String field, Object expectedValue) {
        EntityManager entityManager = jpaFieldAnnotationRegistryService.entityManager();
        PlatformTransactionManager transactionManager = jpaFieldAnnotationRegistryService.transactionManager();
        if (entityManager == null || transactionManager == null) {
            throw new UnsupportedOperationException(
                    "Conditional updates require a Spring-managed EntityManager and PlatformTransactionManager");
        }
        if (!updatableFieldNames.contains(field)) {
            throw new IllegalArgumentException(
                    "Field '" + field + "' is not an updatable persistent field of " + repositoryModelClass.getSimpleName());
        }
        Object id = getId(entity);
        if (id == null) {
            return false;
        }
        requireNotInTrash();
        return Boolean.TRUE.equals(new TransactionTemplate(transactionManager).execute(status -> {
            Map<String, Object> before = isObserved() ? storedValues(entityManager.find(repositoryModelClass, id)) : Map.of();
            if (hooks != null) {
                hooks.beforeUpdates().forEach(hook -> hook.execute(entity));
            }
            CriteriaBuilder cb = entityManager.getCriteriaBuilder();
            CriteriaUpdate<ModelClass> update = cb.createCriteriaUpdate(repositoryModelClass);
            Root<ModelClass> root = update.from(repositoryModelClass);
            for (java.lang.reflect.Field updatable : updatableFields) {
                update.set(root.get(updatable.getName()), readFieldValue(updatable, entity));
            }
            Path<Object> comparedPath = root.get(field);
            Predicate expectedMatch = expectedValue == null
                    ? cb.isNull(comparedPath)
                    : cb.equal(comparedPath, expectedValue);
            Predicate condition = cb.and(cb.equal(root.get(idField.getName()), id), expectedMatch);
            if (visibleRecords != null) {
                Predicate visible = visibleRecords.toPredicate(root, null, cb);
                if (visible != null) {
                    condition = cb.and(condition, visible);
                }
            }
            update.where(condition);
            int matched = entityManager.createQuery(update)
                    .setFlushMode(FlushModeType.COMMIT)
                    .executeUpdate();
            if (matched == 0) {
                return false;
            }
            ModelClass managed = entityManager.find(repositoryModelClass, id);
            if (managed != null) {
                entityManager.refresh(managed);
            }
            if (hooks != null) {
                hooks.afterUpdates().forEach(hook -> hook.execute(entity));
            }
            changed(RecordChange.Type.UPDATED, id, entity, before);
            return true;
        }));
    }

    private Object readFieldValue(java.lang.reflect.Field field, ModelClass entity) {
        try {
            return field.get(entity);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot read field '" + field.getName() + "' on " + repositoryModelClass.getSimpleName(), e);
        }
    }

    /**
     * Update a record in the given table by ID.
     *
     * @param entity The entity to update.
     */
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
    public void updateRecordById(Object id, ModelClass entity) {
        try {
            java.lang.reflect.Field idField = findIdField(repositoryModelClass);
            if (idField != null) {
                idField.setAccessible(true);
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
    public void deleteRecordById(Object id) {
        inTransaction(() -> {
            ModelClass entity = getRecordById(id);
            if (entity != null) {
                Map<String, Object> before = storedValues(entity);
                if (inTrash) {
                    // The hooks ran when the record was moved here
                    repository.deleteById(id);
                    repository.flush();
                    changed(RecordChange.Type.PURGED, id, entity, before);
                    return null;
                }
                hooks.beforeDeletes().forEach(hook -> hook.execute(entity));
                if (deletedField == null) {
                    repository.deleteById(id);
                    repository.flush();
                } else {
                    setDeleted(entity, LocalDateTime.now());
                    repository.saveAndFlush(entity);
                }
                hooks.afterDeletes().forEach(hook -> hook.execute(entity));
                changed(RecordChange.Type.DELETED, id, entity, before);
            }
            return null;
        });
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
            } else if (filter instanceof JsonRouteFilter<String> json) {
                Specification<ModelClass> match = (record, query, builder) -> jsonMatch(json, record, builder);
                conditions = conditions == null ? match : conditions.and(match);
            } else if (filter instanceof ComparisonRouteFilter<String> cmp) {
                Specification<ModelClass> match = (record, query, builder) -> comparisonMatch(cmp, record, builder);
                conditions = conditions == null ? match : conditions.and(match);
            } else if (filter instanceof OrRouteFilter<String> or) {
                Specification<ModelClass> match = (record, query, builder) -> orMatch(or, record, builder);
                conditions = conditions == null ? match : conditions.and(match);
            }
        }
        return conditions;
    }

    private Predicate orMatch(OrRouteFilter<String> or, Path<?> record, CriteriaBuilder builder) {
        if (or.filters().isEmpty()) {
            return builder.conjunction();
        }
        Predicate[] predicates = or.filters().stream()
                .map(child -> singleFilterPredicate(child, record, builder))
                .toArray(Predicate[]::new);
        return builder.or(predicates);
    }

    private Predicate singleFilterPredicate(RouteFilter<String> filter, Path<?> record, CriteriaBuilder builder) {
        if (filter instanceof PeriodRouteFilter<String> period) {
            return within(period, record, builder);
        }
        if (filter instanceof JsonRouteFilter<String> json) {
            return jsonMatch(json, record, builder);
        }
        if (filter instanceof ComparisonRouteFilter<String> cmp) {
            return comparisonMatch(cmp, record, builder);
        }
        if (filter instanceof OrRouteFilter<String> nested) {
            return orMatch(nested, record, builder);
        }
        if (filter instanceof ContainsRouteFilter<String> contains) {
            requireField(contains.field());
            return builder.like(builder.lower(record.get(contains.field()).as(String.class)),
                    "%" + Objects.toString(contains.value(), "").toLowerCase(Locale.ROOT) + "%");
        }
        java.lang.reflect.Field field = requireField(filter.field());
        Object coerced = convertToFieldType(filter.value(), field.getType());
        return coerced == null ? builder.isNull(record.get(filter.field())) : builder.equal(record.get(filter.field()), coerced);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private Predicate comparisonMatch(ComparisonRouteFilter<String> cmp, Path<?> record, CriteriaBuilder builder) {
        Path path = valuePath(cmp.field(), record);
        Object coerced = cmp.operator() == ComparisonRouteFilter.Operator.IS_EMPTY ? null : convertToFieldType(cmp.value(), path.getJavaType());
        return switch (cmp.operator()) {
            case EQUALS -> coerced == null ? builder.isNull(path) : builder.equal(path, coerced);
            case NOT_EQUALS -> coerced == null ? builder.isNotNull(path) : builder.notEqual(path, coerced);
            case CONTAINS -> builder.like(builder.lower(path.as(String.class)),
                    "%" + Objects.toString(cmp.value(), "").toLowerCase(Locale.ROOT) + "%");
            case GREATER_THAN -> builder.greaterThan(path, (Comparable) coerced);
            case LESS_THAN -> builder.lessThan(path, (Comparable) coerced);
            case AT_LEAST -> builder.greaterThanOrEqualTo(path, (Comparable) coerced);
            case AT_MOST -> builder.lessThanOrEqualTo(path, (Comparable) coerced);
            case IS_EMPTY -> path.getJavaType() == String.class
                    ? builder.or(builder.isNull(path), builder.equal(path, "")) : builder.isNull(path);
        };
    }

    /** References are compared by their ID, so that the database doesn't need to load or join the other entity. */
    private Path<?> valuePath(String name, Path<?> record) {
        Class<?> type = requireField(name).getType();
        return type.isAnnotationPresent(jakarta.persistence.Entity.class) ? record.get(name).get(findIdField(type).getName()) : record.get(name);
    }

    @Override
    public Map<Object, Long> countValues(String field, String searchField, String searchValue, List<RouteFilter<String>> filters, int limit) {
        if (hasFilterWithoutValue(filters)) {
            return Map.of();
        }
        boolean search = searchField != null && searchValue != null && !searchValue.isEmpty();
        ModelClass probe = newInstance();
        ExampleMatcher matcher = configureProbeAndMatcher(probe, ExampleMatcher.matchingAll(), search ? searchField : null, search ? searchValue : null, filters);
        Example<ModelClass> example = Example.of(probe, matcher);
        Specification<ModelClass> conditions = conditions(filters);

        EntityManager entityManager = jpaFieldAnnotationRegistryService.entityManager();
        CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        var query = builder.createTupleQuery();
        var record = query.from(repositoryModelClass);
        Path<?> value = valuePath(field, record);
        Expression<Long> count = builder.count(record);
        Predicate matches = QueryByExamplePredicateBuilder.getPredicate(record, builder, example);
        Predicate restricted = conditions == null ? null : conditions.toPredicate(record, query, builder);
        query.multiselect(value, count)
                .where(java.util.stream.Stream.of(matches, restricted).filter(Objects::nonNull).toArray(Predicate[]::new))
                .groupBy(value)
                .orderBy(builder.desc(count), builder.asc(value));
        Map<Object, Long> counts = new LinkedHashMap<>();
        entityManager.createQuery(query).setMaxResults(limit).getResultList()
                .forEach(row -> counts.put(row.get(0), row.get(1, Long.class)));
        return counts;
    }

    private Predicate jsonMatch(JsonRouteFilter<String> json, Path<?> record, CriteriaBuilder builder) {
        requireField(json.field());
        Expression<String> extracted = jsonExtract(record.get(json.field()), json.jsonKey(), builder);
        if (json.value() == null) {
            return builder.isNull(extracted);
        }
        if (json.contains()) {
            return builder.like(builder.lower(extracted), "%" + json.value().toLowerCase(Locale.ROOT) + "%");
        }
        return builder.equal(extracted, json.value());
    }

    private Expression<String> jsonExtract(Path<?> column, String key, CriteriaBuilder builder) {
        if (isPostgres() && builder instanceof HibernateCriteriaBuilder hcb) {
            return hcb.sql("((?)::jsonb ->> ?)", String.class, column, builder.literal(key));
        }
        return builder.function("json_extract", String.class, column, builder.literal("$." + key)).as(String.class);
    }

    private boolean isPostgres() {
        EntityManager em = jpaFieldAnnotationRegistryService != null ? jpaFieldAnnotationRegistryService.entityManager() : null;
        if (em == null) {
            return false;
        }
        try {
            var dialect = em.unwrap(Session.class).getSessionFactory().unwrap(SessionFactoryImplementor.class)
                    .getJdbcServices().getDialect();
            return dialect.getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("postgres");
        } catch (RuntimeException e) {
            return false;
        }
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

    /** Repositories don't need to extend {@link JpaSpecificationExecutor}, because Spring Data's own implementation works for every entity. */
    @SuppressWarnings("unchecked")
    private JpaSpecificationExecutor<ModelClass> filtered() {
        if (repository instanceof JpaSpecificationExecutor<?>) {
            return (JpaSpecificationExecutor<ModelClass>) repository;
        }
        EntityManager entityManager = jpaFieldAnnotationRegistryService == null ? null : jpaFieldAnnotationRegistryService.entityManager();
        if (entityManager == null) {
            throw new IllegalStateException("The repository of " + repositoryModelClass.getSimpleName()
                    + " has to extend JpaSpecificationExecutor to be filtered without an EntityManager");
        }
        return new org.springframework.data.jpa.repository.support.SimpleJpaRepository<>(repositoryModelClass, entityManager);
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
        return filters != null && filters.stream()
                .filter(filter -> !(filter instanceof JsonRouteFilter<?>) && !(filter instanceof ComparisonRouteFilter<?>) && !(filter instanceof OrRouteFilter<?>))
                .anyMatch(filter -> filter.value() == null);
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
                    if (filter instanceof PeriodRouteFilter<?> || filter instanceof JsonRouteFilter<?> || filter instanceof ComparisonRouteFilter<?> || filter instanceof OrRouteFilter<?>) {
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
            filters.stream()
                    .filter(filter -> !(filter instanceof PeriodRouteFilter<?>) && !(filter instanceof JsonRouteFilter<?>) && !(filter instanceof ComparisonRouteFilter<?>) && !(filter instanceof OrRouteFilter<?>))
                    .forEach(filter -> searched.add(filter.field()));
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
    public void updateRecord(ModelClass entity) {
        insertRecord(entity);
    }

    @Override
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
