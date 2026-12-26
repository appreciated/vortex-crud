package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStoreFieldNameResolver;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudForeignKeyResolutionStrategy;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import jakarta.annotation.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Standard {@link DialogPayload} for CRUD form dialogs, supporting an optional {@code entityId}
 * (for editing) and any number of pre-filled {@code initialFieldValues} (for creating entities
 * with pre-populated foreign keys, dates, statuses, or 2D coordinates such as Story Map cells).
 *
 * @param <FieldType> the field identifier type
 */
public class FormDialogPayload<FieldType> implements EntityDialogPayload<Object, FieldType> {

    private final Object entityId;
    private final Map<FieldType, Object> initialFieldValues;

    private FormDialogPayload(@Nullable Object entityId, Map<FieldType, Object> initialFieldValues) {
        this.entityId = entityId;
        this.initialFieldValues = Collections.unmodifiableMap(new LinkedHashMap<>(initialFieldValues));
    }

    @Override
    @Nullable
    public Object entityId() {
        return entityId;
    }

    public Map<FieldType, Object> initialFieldValues() {
        return initialFieldValues;
    }

    @Override
    public void applyBeforeBind(Object entity,
                                VortexCrudDataStore<FieldType, Object> dataStore,
                                VortexCrudContext<Object, FieldType, ?> context) {
        if (initialFieldValues.isEmpty()) {
            return;
        }
        applyFields(entity, dataStore, context);
    }

    @Override
    public void applyBeforeSave(Object entity,
                                VortexCrudDataStore<FieldType, Object> dataStore,
                                VortexCrudContext<Object, FieldType, ?> context) {
        if (initialFieldValues.isEmpty()) {
            return;
        }
        // Re-apply only for fields that were not set by the form (e.g., hidden parent foreign keys)
        for (Map.Entry<FieldType, Object> entry : initialFieldValues.entrySet()) {
            FieldType field = entry.getKey();
            Object value = entry.getValue();
            if (field == null || value == null) {
                continue;
            }
            Object currentValue = context.reflectionService().getValue(entity, field);
            if (currentValue == null) {
                resolveOrSetField(entity, field, value, dataStore, context);
            }
        }
    }

    private void applyFields(Object entity,
                             VortexCrudDataStore<FieldType, Object> dataStore,
                             VortexCrudContext<Object, FieldType, ?> context) {
        for (Map.Entry<FieldType, Object> entry : initialFieldValues.entrySet()) {
            FieldType field = entry.getKey();
            Object value = entry.getValue();
            if (field != null && value != null) {
                resolveOrSetField(entity, field, value, dataStore, context);
            }
        }
    }

    private void resolveOrSetField(Object entity,
                                   FieldType field,
                                   Object value,
                                   VortexCrudDataStore<FieldType, Object> dataStore,
                                   VortexCrudContext<Object, FieldType, ?> context) {
        VortexCrudForeignKeyResolutionStrategy<FieldType> fkStrategy = context.foreignKeyResolutionStrategy();
        VortexCrudDataStoreFieldNameResolver<FieldType> fieldNameResolver = context.fieldNameResolver();
        if (fkStrategy != null && fieldNameResolver != null) {
            fkStrategy.resolveForeignKey(entity, field, value, dataStore, fieldNameResolver);
        } else {
            context.reflectionService().setValue(entity, field, value);
        }
    }

    public static <FieldType> FormDialogPayload<FieldType> empty() {
        return new FormDialogPayload<>(null, Collections.emptyMap());
    }

    public static <FieldType> FormDialogPayload<FieldType> forEntity(@Nullable Object entityId) {
        return new FormDialogPayload<>(entityId, Collections.emptyMap());
    }

    public static <FieldType> FormDialogPayload<FieldType> withField(FieldType field, Object value) {
        return FormDialogPayload.<FieldType>builder().field(field, value).build();
    }

    public static <FieldType> FormDialogPayload<FieldType> withFields(Map<FieldType, Object> initialFieldValues) {
        return new FormDialogPayload<>(null, initialFieldValues != null ? initialFieldValues : Collections.emptyMap());
    }

    public static <FieldType> Builder<FieldType> builder() {
        return new Builder<>();
    }

    public static final class Builder<FieldType> {
        private Object entityId;
        private final Map<FieldType, Object> initialFieldValues = new LinkedHashMap<>();

        public Builder<FieldType> entityId(@Nullable Object entityId) {
            this.entityId = entityId;
            return this;
        }

        public Builder<FieldType> field(@Nullable FieldType field, @Nullable Object value) {
            if (field != null && value != null) {
                this.initialFieldValues.put(field, value);
            }
            return this;
        }

        public Builder<FieldType> fields(@Nullable Map<FieldType, Object> values) {
            if (values != null) {
                values.forEach(this::field);
            }
            return this;
        }

        public FormDialogPayload<FieldType> build() {
            return new FormDialogPayload<>(entityId, initialFieldValues);
        }
    }
}
