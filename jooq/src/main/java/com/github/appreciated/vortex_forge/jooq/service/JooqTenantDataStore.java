package com.github.appreciated.vortex_forge.jooq.service;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.ForeignKey;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.TableField;
import org.jooq.UpdatableRecord;
import org.jooq.impl.DSL;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Keeps the records of several tenants in one table apart. Only records of the current tenant can be read, changed and
 * deleted, new records belong to it, and references to records of other tenants are rejected.
 * <p>
 * Without a tenant every access fails, instead of showing the records of all tenants.
 */
public class JooqTenantDataStore<ModelClass extends UpdatableRecord<ModelClass>> extends JooqDataStore<ModelClass> {

    public <Tenant> JooqTenantDataStore(Class<ModelClass> record, DSLContext dsl, TableField<ModelClass, Tenant> tenantField, Supplier<Tenant> tenant) {
        this(record, dsl, new DataStoreHooks<>(), tenantField, tenant);
    }

    /** @param tenant the current one, or null if there is none */
    public <Tenant> JooqTenantDataStore(Class<ModelClass> record, DSLContext dsl, DataStoreHooks<ModelClass> hooks,
                                        TableField<ModelClass, Tenant> tenantField, Supplier<Tenant> tenant) {
        super(record, dsl, withTenant(hooks, dsl, tenantField, tenant), () -> visible(tenantField, required(tenant)));
    }

    private static <M extends UpdatableRecord<M>, T> Condition visible(TableField<M, T> field, T tenant) {
        return field.eq(tenant);
    }

    private static <T> T required(Supplier<T> tenant) {
        T current = tenant.get();
        if (current == null) {
            throw new IllegalStateException("There is no current tenant");
        }
        return current;
    }

    /** Other hooks already see the tenant. References are checked last, because those hooks could set them. */
    private static <M extends UpdatableRecord<M>, T> DataStoreHooks<M> withTenant(DataStoreHooks<M> hooks, DSLContext dsl,
                                                                               TableField<M, T> field, Supplier<T> tenant) {
        return DataStoreHooks.<M>builder()
                .beforeCreate(entity -> assign(entity, field, required(tenant)))
                .beforeCreates(hooks.beforeCreates())
                .beforeCreate(entity -> check(entity, dsl, field, required(tenant)))
                .afterCreates(hooks.afterCreates())
                .beforeUpdate(entity -> assign(entity, field, required(tenant)))
                .beforeUpdates(hooks.beforeUpdates())
                .beforeUpdate(entity -> check(entity, dsl, field, required(tenant)))
                .afterUpdates(hooks.afterUpdates())
                .beforeDeletes(hooks.beforeDeletes())
                .afterDeletes(hooks.afterDeletes())
                .afterReads(hooks.afterReads())
                .afterChanges(hooks.afterChanges())
                .build();
    }

    private static <M extends UpdatableRecord<M>, T> void assign(M entity, TableField<M, T> field, T tenant) {
        if (entity.get(field) == null) {
            entity.set(field, tenant);
        }
        checkTenant(entity, field, tenant);
    }

    private static <M extends UpdatableRecord<M>, T> void checkTenant(M entity, TableField<M, T> field, T tenant) {
        if (!tenant.equals(entity.get(field))) {
            throw new IllegalArgumentException("The record belongs to another tenant");
        }
    }

    private static <M extends UpdatableRecord<M>, T> void check(M entity, DSLContext dsl, TableField<M, T> field, T tenant) {
        checkTenant(entity, field, tenant);
        List<Condition> missing = new ArrayList<>();
        for (ForeignKey<M, ?> reference : entity.getTable().getReferences()) {
            Table<?> parent = reference.getKey().getTable();
            Field<T> parentTenant = parent.field(field.getName(), field.getDataType());
            // Only changed fields are written
            if (reference.getFields().size() != 1 || parentTenant == null || !entity.touched(reference.getFields().getFirst())
                    || entity.get(reference.getFields().getFirst()) == null) {
                continue;
            }
            missing.add(DSL.notExists(DSL.selectOne().from(parent)
                    .where(sameKey(entity, reference)).and(parentTenant.eq(tenant))));
        }
        if (!missing.isEmpty() && dsl.fetchValue(DSL.select(DSL.field(DSL.or(missing))))) {
            throw new IllegalArgumentException("The record refers to a record of another tenant");
        }
    }

    @SuppressWarnings("unchecked")
    private static Condition sameKey(Record entity, ForeignKey<?, ?> reference) {
        Field<Object> key = (Field<Object>) reference.getKeyFields().getFirst();
        return key.eq(entity.get(reference.getFields().getFirst()));
    }
}
