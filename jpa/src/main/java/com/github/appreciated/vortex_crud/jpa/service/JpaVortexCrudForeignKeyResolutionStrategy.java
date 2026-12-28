package com.github.appreciated.vortex_crud.jpa.service;

import jakarta.persistence.Entity;
import org.springframework.beans.BeanUtils;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStoreFieldNameResolver;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudForeignKeyResolutionStrategy;
import com.github.appreciated.vortex_crud.jpa.service.reflection.JpaReflectionService;
import org.springframework.stereotype.Service;

/**
 * Default implementation of the ForeignKeyResolutionStrategy interface.
 * This implementation sets the foreign key value in the entity using reflection.
 */
@Service
public class JpaVortexCrudForeignKeyResolutionStrategy implements VortexCrudForeignKeyResolutionStrategy<String> {

    private final JpaReflectionService reflectionService;

    public JpaVortexCrudForeignKeyResolutionStrategy(JpaReflectionService reflectionService) {
        this.reflectionService = reflectionService;
    }

    @Override
    public void resolveForeignKey(Object entity, String foreignKeyField, Object foreignKeyValue, VortexCrudDataStore<String, ?> dataStore, VortexCrudDataStoreFieldNameResolver<String> fieldNameResolver) {
        if (foreignKeyField != null && foreignKeyValue != null) {
            Class<?> type = BeanUtils.findPropertyType(foreignKeyField, entity.getClass());
            if (!type.isAnnotationPresent(Entity.class) || type.isInstance(foreignKeyValue)) {
                reflectionService.setValue(entity, foreignKeyField, foreignKeyValue);
            } else if (!foreignKeyValue.equals(reflectionService.getId(reflectionService.getValue(entity, foreignKeyField)))) {
                reflectionService.setValue(entity, foreignKeyField, referenceTo(type, foreignKeyValue));
            }
        }
    }

    /** The ID is all that Hibernate needs to store a reference to an existing record. */
    private Object referenceTo(Class<?> type, Object id) {
        Object reference = BeanUtils.instantiateClass(type);
        reflectionService.setValue(reference, "id", id);
        return reference;
    }
}