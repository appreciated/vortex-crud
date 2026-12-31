package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;

public interface HasDataStore<FieldType, ModelClass> {
    VortexDataStore<FieldType, ModelClass> dataStoreInstance();
}
