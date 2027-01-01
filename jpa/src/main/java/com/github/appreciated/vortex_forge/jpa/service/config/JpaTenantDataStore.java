package com.github.appreciated.vortex_forge.jpa.service.config;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.lang.reflect.Field;
import java.util.function.Supplier;

/**
 * Keeps the records of several tenants in one table apart. Only records of the current tenant can be read, changed and
 * deleted, new records belong to it, and references to records of other tenants are rejected.
 * <p>
 * Without a tenant every access fails, instead of showing the records of all tenants.
 */
public class JpaTenantDataStore<ModelClass> extends JpaRepositoryDataStore<ModelClass> {

    public <Repository extends JpaRepository<ModelClass, ?> & JpaSpecificationExecutor<ModelClass>> JpaTenantDataStore(
            Repository repository, JpaFieldAnnotationRegistryService registry, String tenantProperty, Supplier<?> tenant) {
        this(repository, registry, new DataStoreHooks<>(), tenantProperty, tenant);
    }

    /**
     * @param tenantProperty the property with the key of the tenant. Entities that are kept apart use the same name for it
     * @param tenant         the current one, or null if there is none
     */
    public <Repository extends JpaRepository<ModelClass, ?> & JpaSpecificationExecutor<ModelClass>> JpaTenantDataStore(
            Repository repository, JpaFieldAnnotationRegistryService registry, DataStoreHooks<ModelClass> hooks,
            String tenantProperty, Supplier<?> tenant) {
        super(repository, registry, withTenant(hooks, tenantProperty, tenant),
                (record, query, builder) -> builder.equal(record.get(tenantProperty), required(tenant)));
    }

    private static Object required(Supplier<?> tenant) {
        Object current = tenant.get();
        if (current == null) {
            throw new IllegalStateException("There is no current tenant");
        }
        return current;
    }

    /** Other hooks already see the tenant. References are checked last, because those hooks could set them. */
    private static <M> DataStoreHooks<M> withTenant(DataStoreHooks<M> hooks, String property, Supplier<?> tenant) {
        return DataStoreHooks.<M>builder()
                .beforeCreate(entity -> assign(entity, property, required(tenant)))
                .beforeCreates(hooks.beforeCreates())
                .beforeCreate(entity -> check(entity, property, required(tenant)))
                .afterCreates(hooks.afterCreates())
                .beforeUpdate(entity -> assign(entity, property, required(tenant)))
                .beforeUpdates(hooks.beforeUpdates())
                .beforeUpdate(entity -> check(entity, property, required(tenant)))
                .afterUpdates(hooks.afterUpdates())
                .beforeDeletes(hooks.beforeDeletes())
                .afterDeletes(hooks.afterDeletes())
                .afterReads(hooks.afterReads())
                .afterChanges(hooks.afterChanges())
                .build();
    }

    private static void assign(Object entity, String property, Object tenant) {
        BeanWrapper values = PropertyAccessorFactory.forBeanPropertyAccess(entity);
        if (values.getPropertyValue(property) == null) {
            values.setPropertyValue(property, tenant);
        }
        checkTenant(values, property, tenant, "The record belongs to another tenant");
    }

    private static void checkTenant(BeanWrapper values, String property, Object tenant, String message) {
        if (!tenant.equals(values.getPropertyValue(property))) {
            throw new IllegalArgumentException(message);
        }
    }

    private static void check(Object entity, String property, Object tenant) {
        BeanWrapper values = PropertyAccessorFactory.forBeanPropertyAccess(entity);
        checkTenant(values, property, tenant, "The record belongs to another tenant");
        for (Class<?> type = entity.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!field.isAnnotationPresent(ManyToOne.class) && !field.isAnnotationPresent(OneToOne.class)) {
                    continue;
                }
                Object parent = values.getPropertyValue(field.getName());
                if (parent == null) {
                    continue;
                }
                BeanWrapper parentValues = PropertyAccessorFactory.forBeanPropertyAccess(parent);
                if (parentValues.isReadableProperty(property)) {
                    checkTenant(parentValues, property, tenant, "The record refers to a record of another tenant");
                }
            }
        }
    }
}
