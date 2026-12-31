package com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import lombok.NonNull;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.UpdatableRecord;
import org.jooq.impl.TableImpl;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class JooqDataStoreConfig {

    /**
     * Starts a compile-time typed datastore configuration builder for {@code table}.
     * Only a datastore for {@code R} and {@link TableField}s belonging to {@code R} are accepted.
     */
    public static <R extends TableRecord<R>> TypedBuilder<R> typed(TableImpl<R> table) {
        return new TypedBuilder<>(table);
    }

    public static class TypedBuilder<R extends TableRecord<R>> {
        private final TableImpl<R> table;
        private VortexCrudDataStore<? extends TableField<?, ?>, R> dataStore;
        private final Map<TableField<?, ?>, Field<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> fields = new LinkedHashMap<>();

        private TypedBuilder(TableImpl<R> table) {
            this.table = Objects.requireNonNull(table, "table");
        }

        public TypedBuilder<R> dataStoreInstance(VortexCrudDataStore<? extends TableField<?, ?>, R> dataStore) {
            this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
            return this;
        }

        public TypedBuilder<R> field(TableField<R, ?> field, Field<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config) {
            this.fields.put(Objects.requireNonNull(field, "field"), Objects.requireNonNull(config, "config"));
            return this;
        }

        public TypedBuilder<R> fields(Map<TableField<R, ?>, Field<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> fields) {
            Objects.requireNonNull(fields, "fields").forEach(this::field);
            return this;
        }

        @SuppressWarnings("unchecked")
        public TypedJooqDataStoreConfig<R> build() {
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config =
                    DataStoreConfig.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                            .factory(table)
                            .dataStoreInstance((VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) (Object) dataStore)
                            .fields(Map.copyOf(fields))
                            .build();
            return new TypedJooqDataStoreConfig<>(table, config);
        }
    }

    /**
     * Helper class to add type-safe dataStoreInstance method
     */
    public static class TypeSafeBuilder {
        private final DataStoreConfig.DataStoreConfigBuilder<org.jooq.TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder;

        public TypeSafeBuilder(DataStoreConfig.DataStoreConfigBuilder<org.jooq.TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder) {
            this.builder = builder;
        }

        @SuppressWarnings("unchecked")
        public TypeSafeBuilder dataStoreInstance(VortexCrudDataStore<?, ?> dataStore) {
            builder.dataStoreInstance((VortexCrudDataStore<TableField<?, ?>, org.jooq.TableRecord<?>>) (Object) dataStore);
            return this;
        }

        @SuppressWarnings("unchecked")
        public <R extends UpdatableRecord<R>> TypeSafeBuilder fields(Map<TableField<R, ?>, Field<?, TableField<?, ?>, TableImpl<?>>> fields) {
            builder.fields((Map<TableField<?, ?>, Field<org.jooq.TableRecord<?>, TableField<?, ?>, TableImpl<?>>>) (Object) fields);
            return this;
        }

        public DataStoreConfig<org.jooq.TableRecord<?>, TableField<?, ?>, TableImpl<?>> build() {
            return builder.build();
        }
    }

    public static <R extends UpdatableRecord<R>> Builder<R> builder(TableImpl<R> table, DSLContext dsl) {
        return new Builder<>(table, dsl);
    }

    public static class Builder<R extends UpdatableRecord<R>> {
        private final TableImpl<R> table;
        private final DSLContext dsl;
        private DataStoreHooks<R> hooks = new DataStoreHooks<>();
        private Map<TableField<R, ?>, Field<R, TableField<R, ?>, TableImpl<?>>> fields;

        public Builder(TableImpl<R> table, DSLContext dsl) {
            this.table = table;
            this.dsl = dsl;
        }

        public Builder<R> fields(Map<TableField<R, ?>, Field<R, TableField<R, ?>, TableImpl<?>>> fields) {
            this.fields = fields;
            return this;
        }

        public Builder<R> withHooks(DataStoreHooks<R> hooks) {
            this.hooks = hooks;
            return this;
        }

        @SuppressWarnings("unchecked")
        public DataStoreConfig<R, TableField<R, ?>, TableImpl<?>> build() {
            JooqDataStore<R> store = new JooqDataStore<>((Class<R>) table.getRecordType(), dsl, hooks);
            return DataStoreConfig.<R, TableField<R, ?>, TableImpl<?>>builder()
                    .factory(table)
                    .dataStoreInstance(store)
                    .fields(fields)
                    .build();
        }
    }

    // Legacy support restored for compatibility with examples
    public static <R extends UpdatableRecord<R>> TypeSafeBuilder of(TableImpl<R> factory) {
         DataStoreConfig.DataStoreConfigBuilder<org.jooq.TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder =
                 DataStoreConfig.<org.jooq.TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                         .factory(factory);
         return new TypeSafeBuilder(builder);
    }
}
