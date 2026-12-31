package com.github.appreciated.vortex_forge.jpa.service;

import jakarta.persistence.Entity;
import org.springframework.beans.BeanUtils;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexForeignKeyResolutionStrategy;
import com.github.appreciated.vortex_forge.jpa.service.reflection.JpaReflectionService;
import org.springframework.stereotype.Service;

/**
 * Default implementation of the ForeignKeyResolutionStrategy interface.
 * This implementation sets the foreign key value in the entity using reflection.
 */
@Service
public class JpaVortexForeignKeyResolutionStrategy implements VortexForeignKeyResolutionStrategy<String> {

    private final JpaReflectionService reflectionService;

    public JpaVortexForeignKeyResolutionStrategy(JpaReflectionService reflectionService) {
        this.reflectionService = reflectionService;
    }

    @Override
    public void resolveForeignKey(Object entity, String foreignKeyField, Object foreignKeyValue, VortexDataStore<String, ?> dataStore, VortexDataStoreFieldNameResolver<String> fieldNameResolver) {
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