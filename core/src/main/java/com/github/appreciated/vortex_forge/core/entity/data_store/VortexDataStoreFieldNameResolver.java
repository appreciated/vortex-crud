package com.github.appreciated.vortex_forge.core.entity.data_store;

public interface VortexDataStoreFieldNameResolver<FieldType> {

    String getKeyForFieldType(FieldType fieldId);
}
