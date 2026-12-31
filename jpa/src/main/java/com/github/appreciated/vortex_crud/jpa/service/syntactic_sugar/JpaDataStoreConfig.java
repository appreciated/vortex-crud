package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.github.appreciated.vortex_crud.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_crud.jpa.service.datastore.JpaFieldService;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Map;
import java.util.Objects;

public class JpaDataStoreConfig {

    public static <T> Builder<T> builder(JpaRepository<T, ?> repository, JpaRepositoryDataStore<T> store) {
        return new Builder<>(repository, store);
    }

    /**
     * Starts a compile-time typed JPA datastore configuration builder bound to {@code entityType}.
     */
    public static <T> TypedBuilder<T> typed(
            Class<T> entityType,
            JpaRepository<T, ?> repository,
            JpaRepositoryDataStore<T> store
    ) {
        return new TypedBuilder<>(entityType, repository, store);
    }

    public static class TypedBuilder<T> {
        private final Class<T> entityType;
        private final Builder<T> delegate;

        private TypedBuilder(Class<T> entityType, JpaRepository<T, ?> repository, JpaRepositoryDataStore<T> store) {
            this.entityType = Objects.requireNonNull(entityType, "entityType");
            this.delegate = new Builder<>(repository, store);
        }

        public TypedBuilder<T> withServices(
                JpaFieldService fieldService,
                Map<Class<?>, VortexCrudDataStore> storeMap) {
            delegate.withServices(fieldService, storeMap);
            return this;
        }

        public TypedBuilder<T> fields(Map<String, Field<JpaRepository<?, ?>, String, JpaRepository<?, ?>>> fields) {
            delegate.fields(fields);
            return this;
        }

        public TypedJpaDataStoreConfig<T> build() {
            return new TypedJpaDataStoreConfig<>(entityType, delegate.build());
        }
    }

    public static class Builder<T> {
        private final JpaRepository<T, ?> repository;
        private final JpaRepositoryDataStore<T> store;
        private JpaFieldService fieldService;
        private Map<Class<?>, VortexCrudDataStore> storeMap;
        private Map<String, Field<JpaRepository<?, ?>, String, JpaRepository<?, ?>>> fields;

        public Builder(JpaRepository<T, ?> repository, JpaRepositoryDataStore<T> store) {
            this.repository = repository;
            this.store = store;
        }

        public Builder<T> withServices(
                JpaFieldService fieldService,
                Map<Class<?>, VortexCrudDataStore> storeMap) {
            this.fieldService = fieldService;
            this.storeMap = storeMap;
            return this;
        }

        public Builder<T> fields(Map<String, Field<JpaRepository<?, ?>, String, JpaRepository<?, ?>>> fields) {
            this.fields = fields;
            return this;
        }

        public DataStoreConfig<JpaRepository<?, ?>, String, JpaRepository<?, ?>> build() {
            Map<String, Field<JpaRepository<?, ?>, String, JpaRepository<?, ?>>> finalFields;

            if (fields != null) {
                finalFields = fields;
            } else if (fieldService != null && storeMap != null) {
                finalFields = fieldService.getFieldsForDataStore(store, storeMap);
            } else {
                throw new IllegalStateException("Must provide fields manually or via services");
            }

            return DataStoreConfig.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder()
                    .factory(repository)
                    .dataStoreInstance((VortexCrudDataStore) store)
                    .fields(finalFields)
                    .build();
        }
    }
}
