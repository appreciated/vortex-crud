package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.Map;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class DataStoreConfig<ModelClass, FieldType, RepositoryType> implements HasDataStore<FieldType, ModelClass>, ValidatableConfiguration {

    private RepositoryType factory;
    @lombok.NonNull
    private VortexDataStore<FieldType, ModelClass> dataStoreInstance;

    @lombok.NonNull
    private Map<FieldType, Field<ModelClass, FieldType, RepositoryType>> fields;

    @Builder.Default
    private DataStoreHooks<?> hooks = new DataStoreHooks<>();

    /** The same fields for the deleted records. A {@link ListRoute} with it shows the trash, where users can restore them. */
    public DataStoreConfig<ModelClass, FieldType, RepositoryType> trash() {
        return new DataStoreConfig<>(factory, dataStoreInstance.trash(), fields, hooks);
    }
}
