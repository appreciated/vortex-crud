package com.github.appreciated.vortex_forge.security.userstore.local.test;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Service
@Primary
public class StringFieldNameResolver implements VortexDataStoreFieldNameResolver<String> {
    @Override
    public String getKeyForFieldType(String fieldName) {
        return fieldName;
    }
}
