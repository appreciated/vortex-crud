package com.github.appreciated.vortex_forge.jpa.service;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import org.springframework.stereotype.Service;

@Service
public class JpaDataStoreFieldNameResolver implements VortexDataStoreFieldNameResolver<String> {

    @Override
    public String getKeyForFieldType(String tableField) {
        return tableField;
    }
}
