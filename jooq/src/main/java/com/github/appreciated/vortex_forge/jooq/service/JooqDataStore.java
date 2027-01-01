package com.github.appreciated.vortex_forge.jooq.service;

import java.util.stream.Collectors;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.function.Supplier;
import java.util.Objects;
import org.jooq.exception.DataTypeException;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.config.model.RecordChange;
import com.github.appreciated.vortex_forge.core.config.model.RecordHistory;
import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.JsonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.OrRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.entity.data_store.TrashSupport;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import jakarta.validation.constraints.NotNull;
import org.jooq.*;
import org.jooq.impl.DSL;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collections;
import java.util.List;

/**
 * Service for managing dynamic entities using an EntityManager.
 * Provides methods for CRUD operations and lazy loading data from the database.
 */
public class JooqDataStore<ModelClass extends UpdatableRecord<ModelClass>> implements VortexDataStore<TableField<ModelClass, ?>, ModelClass> {

    private final DSLContext dslContext;
    private final Class<ModelClass> record;
    private final JooqVortexDataStoreUtilStrategy utilStrategy;
    private final DataStoreHooks<ModelClass> hooks;

    private final Supplier<Condition> visibleRecords;
    /** The same with deleted records, if this datastore keeps them. */
    private final Supplier<Condition> visibleWithDeleted;
    private final TableField<ModelClass, LocalDateTime> deletedField;
    private final boolean inTrash;

    public JooqDataStore(Class<ModelClass> record, DSLContext dslContext) {
        this(record, dslContext, new DataStoreHooks<>());
    }

    public JooqDataStore(Class<ModelClass> record, DSLContext dslContext, DataStoreHooks<ModelClass> hooks) {
        this(record, dslContext, hooks, DSL::noCondition);
    }

    /**
     * @param visibleRecords limits all reads, updates and deletions, usually depending on the current user. It applies
     *                       wherever this datastore is used, so background tasks need their own datastore without it.
     */
    public JooqDataStore(Class<ModelClass> record, DSLContext dslContext, DataStoreHooks<ModelClass> hooks, Supplier<Condition> visibleRecords) {
        this(record, dslContext, hooks, visibleRecords, null, false);
    }

    private JooqDataStore(Class<ModelClass> record, DSLContext dslContext, DataStoreHooks<ModelClass> hooks, Supplier<Condition> visibleRecords,
                          TableField<ModelClass, LocalDateTime> deletedField, boolean inTrash) {
        this.record = Objects.requireNonNull(record, "record");
        this.dslContext = dslContext;
        this.hooks = Objects.requireNonNull(hooks, "hooks");
        this.visibleWithDeleted = visibleRecords;
        this.visibleRecords = deletedField == null ? visibleRecords
                : () -> visibleRecords.get().and(inTrash ? deletedField.isNotNull() : deletedField.isNull());
        this.deletedField = deletedField;
        this.inTrash = inTrash;
        utilStrategy = new JooqVortexDataStoreUtilStrategy();
    }

    /**
     * Returns this datastore with a trash. Deleting a record then only sets the given field, and all reads leave out
     * records that have it set. {@link #trash()} finds them. Queries that read directly have to leave them out
     * themselves, and unique constraints still apply to them.
     *
     * @param deletedField the time of the deletion, null for all other records
     */
    public JooqDataStore<ModelClass> withTrash(TableField<ModelClass, LocalDateTime> deletedField) {
        return new JooqDataStore<>(record, dslContext, hooks, visibleWithDeleted, Objects.requireNonNull(deletedField, "deletedField"), false);
    }

    @Override
    public JooqDataStore<ModelClass> trash() {
        if (deletedField == null) {
            throw new UnsupportedOperationException("The datastore of " + getTable().getName() + " deletes records right away. Use withTrash to keep them");
        }
        return new JooqDataStore<>(record, dslContext, hooks, visibleWithDeleted, deletedField, true);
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
        restoreRecordById(utilStrategy.getId(entity));
    }

    @Override
    public void restoreRecordById(Object id) {
        if (!inTrash) {
            throw new UnsupportedOperationException("Only records in the trash can be restored");
        }
        inTransaction(() -> {
            ModelClass entity = getRecordById(id);
            if (entity != null) {
                Map<String, Object> before = storedValues(id);
                entity.set(deletedField, null);
                hooks.beforeUpdates().forEach(hook -> hook.execute(entity));
                dslContext.executeUpdate(entity);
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
        return TrashSupport.deleteEach(dslContext.select(getPrimaryKeyField()).from(getTable())
                .where(visible(deletedField.lt(deletedBefore))).fetch(0), this::deleteRecordById);
    }

    private void requireNotInTrash() {
        if (inTrash) {
            throw new UnsupportedOperationException("Records in the trash can only be restored or deleted");
        }
    }

    @Override
    public RecordHistory<ModelClass> history() {
        return hooks.history();
    }

    /** Locks the record, so that nobody else changes it between reading and writing it. SQLite has a single writer anyway. */
    @SuppressWarnings("unchecked")
    private Map<String, Object> storedValues(Object id) {
        if (hooks.afterChanges().isEmpty()) {
            return Map.of();
        }
        var query = dslContext.selectFrom(getTable()).where(((Field<Object>) getPrimaryKeyField()).eq(id));
        ModelClass stored = dslContext.family() == SQLDialect.SQLITE ? query.fetchOne() : query.forUpdate().fetchOne();
        return stored == null ? Map.of() : stored.intoMap();
    }

    private void changed(RecordChange.Type type, Object id, ModelClass entity, Map<String, Object> before) {
        if (!hooks.afterChanges().isEmpty()) {
            hooks.changed(new RecordChange<>(type, id, entity, before, storedValues(id)));
        }
    }

    public Class<ModelClass> getModelClass() {
        return record;
    }

    @Override
    public void updateRecord(ModelClass entity) {
        updateRecordById(entity);
    }

    @Override
    public void deleteRecord(ModelClass entity) {
        deleteRecordById(utilStrategy.getId(entity));
    }

    @Override
    public ModelClass newInstance() {
        try {
            return record.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new RuntimeException("Failed to create new instance of " + record.getName(), e);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public Object insertRecord(ModelClass entity) {
        requireNotInTrash();
        Field<Object> idField = (Field<Object>) getPrimaryKeyField();
        Object givenId = entity.get(idField);
        try {
            return inTransaction(() -> {
                hooks.beforeCreates().forEach(hook -> hook.execute(entity));
                ModelClass dst = dslContext.newRecord(getTable());
                dst.from(entity);
                dst.store();
                entity.from(dst);

                hooks.afterCreates().forEach(hook -> hook.execute(entity));
                changed(RecordChange.Type.CREATED, dst.get(idField), entity, Map.of());

                return utilStrategy.getId(dst);
            });
        } catch (RuntimeException failure) {
            // The record doesn't exist, so a form that keeps it has to create it again
            entity.set(idField, givenId);
            throw failure;
        }
    }

    /** Hooks and the write are saved together or not at all. */
    private <T> T inTransaction(Supplier<T> operation) {
        return TransactionSynchronizationManager.isActualTransactionActive() ? operation.get()
                : dslContext.transactionResult(configuration -> operation.get());
    }

    @Override
    public List<ModelClass> getRecordsFromTable(int offset, int limit) {
        return fetch(DSL.noCondition(), List.of(), offset, limit);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ModelClass> getRecordsFromTableWhereColumnEquals(TableField<ModelClass, ?> filterField, Object filterValue, int offset, int limit) {
        if (filterValue == null) {
            return Collections.emptyList();
        }
        return fetch(((Field<Object>) filterField).eq(filterValue), List.of(), offset, limit);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ModelClass> getRecordsFromTableWhereColumnEqualsOrdered(TableField<ModelClass, ?> filterField,
                                                                        Object filterValue,
                                                                        TableField<ModelClass, ?> orderField,
                                                                        int offset,
                                                                        int limit) {
        if (filterValue == null) {
            return Collections.emptyList();
        }
        return fetch(((Field<Object>) filterField).eq(filterValue), List.of(orderField.asc()), offset, limit);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ModelClass> getRecordsFromTableWhereColumnIn(TableField<ModelClass, ?> filterField, List<String> filterValues, int offset, int limit) {
        return fetch(((Field<String>)filterField).in(filterValues), List.of(), offset, limit);
    }

    @Override
    public List<ModelClass> getRecordsFromTableWhereColumnLike(TableField<ModelClass, ?> filterField, Object filterValue, int offset, int limit) {
        return fetch(filterField.likeIgnoreCase("%" + filterValue + "%"), List.of(), offset, limit);
    }

    @Override
    @SuppressWarnings("unchecked")
    public ModelClass getRecordById(Object id) {
        return dslContext.select()
                .from(getTable())
                .where(visible(((Field<Object>) getPrimaryKeyField()).eq(id)))
                .fetchOptionalInto(record)
                .orElse(null);
    }

    @Override
    public Map<Object, ModelClass> getRecordsByIds(Collection<?> ids) {
        return fetch(getPrimaryKeyField().in(ids), List.of(), 0, ids.size()).stream()
                .collect(Collectors.toMap(entity -> entity.get(getPrimaryKeyField()), entity -> entity));
    }

    @Override
    public void updateRecordById(ModelClass entity) {
        requireNotInTrash();
        Object id = entity.get(getPrimaryKeyField());
        inTransaction(() -> {
            Map<String, Object> before = storedValues(id);
            hooks.beforeUpdates().forEach(hook -> hook.execute(entity));
            Condition visible = visibleRecords.get();
            if (!visible.equals(DSL.noCondition()) && !dslContext.fetchExists(getTable(), DSL.condition(entity.key()).and(visible))) {
                throw new IllegalArgumentException("There is no record to update that the current user can see");
            }
            dslContext.executeUpdate(entity);
            hooks.afterUpdates().forEach(hook -> hook.execute(entity));
            changed(RecordChange.Type.UPDATED, id, entity, before);
            return null;
        });
    }

    @Override
    public Runnable guardFormUpdate(ModelClass entity, VortexTransactions transactions, Runnable update) {
        Object id = entity.get(getPrimaryKeyField());
        Object[] original = entity.intoArray();
        for (int i = 0; i < original.length; i++) {
            if (original[i] instanceof byte[] bytes) {
                original[i] = bytes.clone();
            } else if (original[i] instanceof Object[] values) {
                original[i] = values.clone();
            }
        }
        return () -> transactions.updateFormRecord(() -> {
            ModelClass current = getRecordById(id);
            return current != null && Arrays.deepEquals(original, current.intoArray());
        }, update);
    }

    @Override
    public boolean supportsConditionalUpdate(TableField<ModelClass, ?> field) {
        return getTable().equals(field.getTable());
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean updateRecordByIdIfUnchanged(ModelClass entity, TableField<ModelClass, ?> field, Object expectedValue) {
        requireNotInTrash();
        Field<Object> comparedField = (Field<Object>) field;
        Object id = entity.get(getPrimaryKeyField());
        return inTransaction(() -> {
            Map<String, Object> before = storedValues(id);
            hooks.beforeUpdates().forEach(hook -> hook.execute(entity));
            Condition unchanged = visible(DSL.condition(entity.key())).and(comparedField.isNotDistinctFrom(expectedValue));
            // jOOQ skips the statement and reports no match if there is nothing to write
            int matched = entity.changed()
                    ? dslContext.executeUpdate(entity, unchanged)
                    : dslContext.fetchCount(getTable(), unchanged);
            if (matched == 0) {
                return false;
            }
            hooks.afterUpdates().forEach(hook -> hook.execute(entity));
            changed(RecordChange.Type.UPDATED, id, entity, before);
            return true;
        });
    }

    @Override
    @SuppressWarnings("unchecked")
    public void deleteRecordById(Object id) {
        inTransaction(() -> {
            ModelClass entity = getRecordById(id);
            if (entity != null) {
                Map<String, Object> before = storedValues(id);
                Condition deleted = visible(((Field<Object>) getPrimaryKeyField()).eq(id));
                if (inTrash) {
                    // The hooks ran when the record was moved here
                    dslContext.deleteFrom(getTable()).where(deleted).execute();
                    changed(RecordChange.Type.PURGED, id, entity, before);
                    return null;
                }
                hooks.beforeDeletes().forEach(hook -> hook.execute(entity));
                if (deletedField == null) {
                    dslContext.deleteFrom(getTable()).where(deleted).execute();
                } else {
                    dslContext.update(getTable()).set(deletedField, LocalDateTime.now()).where(deleted).execute();
                }
                hooks.afterDeletes().forEach(hook -> hook.execute(entity));
                changed(RecordChange.Type.DELETED, id, entity, before);
            }
            return null;
        });
    }

    @Override
    @SuppressWarnings("unchecked")
    public TableField<ModelClass, ?> getIdField() {
        UniqueKey<?> primaryKey = getTable().getPrimaryKey();
        if (primaryKey == null || primaryKey.getFields().size() != 1) {
            throw new UnsupportedOperationException("Table " + getTable().getName() + " does not have a single primary key field");
        }
        return (TableField<ModelClass, ?>) primaryKey.getFields().getFirst();
    }

    @Override
    public Object parseId(String id) {
        try {
            Object parsed = getIdField().getDataType().convert(id);
            if (parsed != null) {
                return parsed;
            }
        } catch (DataTypeException e) {
            throw new IllegalArgumentException("Invalid ID: " + id, e);
        }
        throw new IllegalArgumentException("Invalid ID: " + id);
    }

    @Override
    public int count() {
        return dslContext.fetchCount(getTable(), visibleRecords.get());
    }

    @SuppressWarnings("unchecked")
    private Condition conditionFor(RouteFilter<TableField<ModelClass, ?>> filter) {
        if (filter instanceof ContainsRouteFilter<?> contains) {
            return filter.field().cast(String.class).containsIgnoreCase(contains.value());
        }
        if (filter instanceof PeriodRouteFilter<TableField<ModelClass, ?>> period) {
            return conditionFor(period);
        }
        if (filter instanceof JsonRouteFilter<TableField<ModelClass, ?>> json) {
            return conditionFor(json);
        }
        if (filter instanceof ComparisonRouteFilter<TableField<ModelClass, ?>> cmp) {
            return conditionFor(cmp);
        }
        if (filter instanceof OrRouteFilter<TableField<ModelClass, ?>> or) {
            if (or.filters().isEmpty()) {
                return DSL.trueCondition();
            }
            return or.filters().stream()
                    .map(this::conditionFor)
                    .reduce(Condition::or)
                    .orElse(DSL.trueCondition());
        }
        return ((Field<Object>) filter.field()).eq(filter.value());
    }

    @SuppressWarnings("unchecked")
    private Condition conditionFor(ComparisonRouteFilter<TableField<ModelClass, ?>> cmp) {
        Field<Object> field = (Field<Object>) cmp.field();
        Object coerced = coerceForField(cmp.field(), cmp.value());
        return switch (cmp.operator()) {
            case EQUALS -> coerced == null ? field.isNull() : field.eq(coerced);
            case NOT_EQUALS -> coerced == null ? field.isNotNull() : field.ne(coerced);
            case CONTAINS -> cmp.field().cast(String.class).containsIgnoreCase(Objects.toString(cmp.value(), ""));
            case GREATER_THAN -> field.gt(coerced);
            case LESS_THAN -> field.lt(coerced);
            case AT_LEAST -> field.ge(coerced);
            case AT_MOST -> field.le(coerced);
            case IS_EMPTY -> cmp.field().getType() == String.class
                    ? field.isNull().or(field.cast(String.class).eq("")) : field.isNull();
        };
    }

    private Object coerceForField(TableField<ModelClass, ?> field, Object value) {
        if (value == null || field.getType().isInstance(value)) {
            return value;
        }
        Class<?> target = field.getType();
        if (value instanceof LocalDateTime time) {
            return PeriodRouteFilter.as(target, time);
        }
        if (target.isEnum()) {
            return DSL.val(value, field).getValue();
        }
        String text = value.toString().trim();
        if (target == Integer.class || target == int.class) return Integer.parseInt(text);
        if (target == Long.class || target == long.class) return Long.parseLong(text);
        if (target == Double.class || target == double.class) return Double.parseDouble(text);
        if (target == Float.class || target == float.class) return Float.parseFloat(text);
        if (target == java.math.BigDecimal.class) return new java.math.BigDecimal(text);
        if (target == Boolean.class || target == boolean.class) return Boolean.parseBoolean(text);
        if (target == java.time.LocalDate.class) return java.time.LocalDate.parse(text);
        if (target == java.time.LocalDateTime.class) return java.time.LocalDateTime.parse(text);
        return value;
    }

    private Condition conditionFor(JsonRouteFilter<TableField<ModelClass, ?>> json) {
        Field<String> extracted = jsonExtract(json.field(), json.jsonKey());
        if (json.value() == null) {
            return extracted.isNull();
        }
        return json.contains()
                ? extracted.containsIgnoreCase(json.value())
                : extracted.eq(json.value());
    }

    private Field<String> jsonExtract(Field<?> column, String key) {
        if (dslContext.family() == SQLDialect.POSTGRES) {
            return DSL.field("(({0})::jsonb ->> {1})", String.class, column, DSL.inline(key));
        }
        return DSL.field("CAST(json_extract({0}, {1}) AS TEXT)", String.class, column, DSL.inline("$." + key));
    }

    private Condition conditionFor(PeriodRouteFilter<TableField<ModelClass, ?>> period) {
        Condition startsWithin = atLeast(period.field(), period.from());
        Condition endsLater = period.endField() == null ? startsWithin
                : atLeast(period.endField(), period.from()).or(period.endField().isNull().and(startsWithin));
        return atMost(period.field(), period.to()).and(endsLater);
    }

    private static <T> Condition atLeast(Field<T> field, LocalDateTime time) {
        return field.ge(PeriodRouteFilter.as(field.getType(), time));
    }

    private static <T> Condition atMost(Field<T> field, LocalDateTime time) {
        return field.le(PeriodRouteFilter.as(field.getType(), time));
    }

    @Override
    public int countWhereColumnLike(TableField<ModelClass, ?> filterField, String filterValue) {
        return dslContext.fetchCount(
                getTable(),
                visible(filterField.likeIgnoreCase("%" + filterValue + "%"))
        );
    }

    @Override
    @SuppressWarnings("unchecked")
    public int countWhereFiltersEqual(java.util.List<RouteFilter<TableField<ModelClass, ?>>> filters) {
        Condition condition = conditionFor(filters);
        return dslContext.fetchCount(getTable(), visible(condition));
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ModelClass> getRecordsFromTableWhereFiltersEqual(java.util.List<RouteFilter<TableField<ModelClass, ?>>> filters, int offset, int limit) {
        Condition condition = conditionFor(filters);
        return fetch(condition, List.of(), offset, limit);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ModelClass> getRecordsFromTableWhereColumnLikeAndFiltersEqual(TableField<ModelClass, ?> searchField, Object searchValue, java.util.List<RouteFilter<TableField<ModelClass, ?>>> filters, int offset, int limit) {
        Condition condition = searchField.likeIgnoreCase("%" + searchValue + "%").and(conditionFor(filters));
        return fetch(condition, List.of(), offset, limit);
    }

    @Override
    public Map<Object, Long> countValues(TableField<ModelClass, ?> field, TableField<ModelClass, ?> searchField, String searchValue, List<RouteFilter<TableField<ModelClass, ?>>> filters, int limit) {
        Condition condition = conditionFor(filters);
        if (searchField != null && searchValue != null && !searchValue.isEmpty()) {
            condition = condition.and(searchField.likeIgnoreCase("%" + searchValue + "%"));
        }
        Field<Integer> count = DSL.count();
        Map<Object, Long> counts = new LinkedHashMap<>();
        dslContext.select(field, count)
                .from(getTable())
                .where(visible(condition))
                .groupBy(field)
                .orderBy(count.desc(), field)
                .limit(limit)
                .forEach(row -> counts.put(row.value1(), row.value2().longValue()));
        return counts;
    }

    @Override
    @SuppressWarnings("unchecked")
    public int countWhereColumnLikeAndFiltersEqual(TableField<ModelClass, ?> searchField, String searchValue, java.util.List<RouteFilter<TableField<ModelClass, ?>>> filters) {
        Condition condition = searchField.likeIgnoreCase("%" + searchValue + "%").and(conditionFor(filters));
        return dslContext.fetchCount(
                getTable(),
                visible(condition)
        );
    }

    @Override
    public List<ModelClass> getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(TableField<ModelClass, ?> searchField, Object searchValue, java.util.List<RouteFilter<TableField<ModelClass, ?>>> filters, TableField<ModelClass, ?> orderField, int offset, int limit) {
        Condition search = searchField == null ? DSL.noCondition() : searchField.likeIgnoreCase("%" + searchValue + "%");
        return fetch(search.and(conditionFor(filters)), List.of(orderField.asc().nullsLast()), offset, limit);
    }

    @Override
    public List<ModelClass> getLastRecordsWhereFiltersEqual(List<RouteFilter<TableField<ModelClass, ?>>> filters, TableField<ModelClass, ?> orderField, int limit) {
        List<OrderField<?>> order = new ArrayList<>(List.of(orderField.desc().nullsLast()));
        UniqueKey<ModelClass> primaryKey = getTable().getPrimaryKey();
        if (primaryKey != null) {
            primaryKey.getFields().forEach(field -> order.add(field.desc()));
        }
        return fetch(conditionFor(filters), order, 0, limit);
    }

    private Condition conditionFor(List<RouteFilter<TableField<ModelClass, ?>>> filters) {
        return filters == null ? DSL.noCondition() : DSL.and(filters.stream().map(this::conditionFor).toList());
    }

    /** Always sorted by the primary key in the end. Otherwise records could be missing or appear twice when paging. */
    private List<ModelClass> fetch(Condition condition, List<? extends OrderField<?>> order, int offset, int limit) {
        List<OrderField<?>> fullOrder = new ArrayList<>(order);
        UniqueKey<ModelClass> primaryKey = getTable().getPrimaryKey();
        if (primaryKey != null) {
            fullOrder.addAll(primaryKey.getFields());
        }
        return List.copyOf(dslContext.selectFrom(getTable())
                .where(visible(condition))
                .orderBy(fullOrder)
                .limit(limit)
                .offset(offset)
                .fetchInto(record));
    }

    private Condition visible(Condition condition) {
        return condition.and(visibleRecords.get());
    }

    @NotNull
    private Table<ModelClass> getTable() {
        ModelClass modelInstance = newInstance();
        return modelInstance.getTable();
    }

    private TableField<?, ?> getPrimaryKeyField() {
        Table<?> table = getTable();
        UniqueKey<?> pk = table.getPrimaryKey();
        if (pk == null || pk.getFields().isEmpty()) {
            throw new IllegalStateException("Table " + table.getName() + " does not have a primary key defined.");
        }
        return pk.getFields().get(0);
    }

}
