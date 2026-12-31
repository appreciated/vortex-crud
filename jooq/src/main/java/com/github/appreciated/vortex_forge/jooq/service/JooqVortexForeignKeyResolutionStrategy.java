package com.github.appreciated.vortex_forge.jooq.service;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexForeignKeyResolutionStrategy;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import org.jooq.TableField;
import org.springframework.stereotype.Service;

/**
 * Default implementation of the ForeignKeyResolutionStrategy interface.
 * This implementation simply sets the foreign key value in the entity using the field name resolver.
 */
@Service
public class JooqVortexForeignKeyResolutionStrategy implements VortexForeignKeyResolutionStrategy<TableField<?, ?>> {

    private final ReflectionService<TableField<?, ?>> reflectionService;

    public JooqVortexForeignKeyResolutionStrategy(ReflectionService<TableField<?, ?>> reflectionService) {
        this.reflectionService = reflectionService;
    }

    @Override
    public void resolveForeignKey(Object entity, TableField<?, ?> foreignKeyField, Object foreignKeyValue, VortexDataStore<TableField<?, ?>, ?> dataStore, VortexDataStoreFieldNameResolver<TableField<?, ?>> fieldNameResolver) {
        if (foreignKeyField != null && foreignKeyValue != null) {
            reflectionService.setValue(entity, foreignKeyField, foreignKeyValue);
        }
    }
}