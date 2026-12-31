package com.github.appreciated.vortex_forge.security.userstore.local.test;

import com.github.appreciated.vortex_forge.core.config.model.ManyToMany;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.ManyToManyPersistenceStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class StringManyToManyPersistenceStrategy implements ManyToManyPersistenceStrategy<Object, String, String> {

    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final ReflectionService<String> reflectionService;

    public StringManyToManyPersistenceStrategy(@Qualifier("stringDataStoreUtilStrategy") VortexDataStoreUtilStrategy dataStoreUtil, ReflectionService<String> reflectionService) {
        this.dataStoreUtil = dataStoreUtil;
        this.reflectionService = reflectionService;
    }

    @Override
    public java.util.Collection<Object> resolveManyToMany(VortexDataStore<String, ?> targetDataStore, ManyToMany<Object, String, String> manyToMany, Object sourceId) {
        return List.of();
    }

    @Override
    public void insert(Object sourceId, List<Object> targetObjects, ManyToMany<Object, String, String> manyToMany) {
        // Stub implementation for tests
    }

    @Override
    public void deleteAll(Object sourceId, List<Object> targetObjects, ManyToMany<Object, String, String> manyToMany) {
        // Stub implementation for tests
    }

    @Override
    public String getObjectId(Object object) {
        return object != null ? object.toString() : null;
    }
}
