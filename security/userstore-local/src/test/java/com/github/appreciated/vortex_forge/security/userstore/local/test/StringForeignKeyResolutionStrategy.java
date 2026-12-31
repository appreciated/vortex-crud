package com.github.appreciated.vortex_forge.security.userstore.local.test;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexForeignKeyResolutionStrategy;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Service
public class StringForeignKeyResolutionStrategy implements VortexForeignKeyResolutionStrategy<String> {

    @Override
    public void resolveForeignKey(Object entity, String foreignKeyField, Object foreignKeyValue, VortexDataStore<String, ?> dataStore, VortexDataStoreFieldNameResolver<String> fieldNameResolver) {
        // Empty implementation for test purposes
    }
}
