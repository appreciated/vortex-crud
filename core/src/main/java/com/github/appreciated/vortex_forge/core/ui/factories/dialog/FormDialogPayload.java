package com.github.appreciated.vortex_forge.core.ui.factories.dialog;

import com.github.appreciated.vortex_forge.core.config.model.OrRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexForeignKeyResolutionStrategy;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import jakarta.annotation.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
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
    private final Map<FieldType, Object> defaultValues;

    private FormDialogPayload(@Nullable Object entityId, Map<FieldType, Object> initialFieldValues, Map<FieldType, Object> defaultValues) {
        this.entityId = entityId;
        this.initialFieldValues = Collections.unmodifiableMap(new LinkedHashMap<>(initialFieldValues));
        this.defaultValues = Collections.unmodifiableMap(new LinkedHashMap<>(defaultValues));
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
                                VortexDataStore<FieldType, Object> dataStore,
                                VortexContext<Object, FieldType, ?> context) {
        applyFields(defaultValues, entity, dataStore, context);
        applyFields(initialFieldValues, entity, dataStore, context);
    }

    @Override
    public void applyBeforeSave(Object entity,
                                VortexDataStore<FieldType, Object> dataStore,
                                VortexContext<Object, FieldType, ?> context) {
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

    private void applyFields(Map<FieldType, Object> values,
                             Object entity,
                             VortexDataStore<FieldType, Object> dataStore,
                             VortexContext<Object, FieldType, ?> context) {
        for (Map.Entry<FieldType, Object> entry : values.entrySet()) {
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
                                   VortexDataStore<FieldType, Object> dataStore,
                                   VortexContext<Object, FieldType, ?> context) {
        VortexForeignKeyResolutionStrategy<FieldType> fkStrategy = context.foreignKeyResolutionStrategy();
        VortexDataStoreFieldNameResolver<FieldType> fieldNameResolver = context.fieldNameResolver();
        if (fkStrategy != null && fieldNameResolver != null) {
            fkStrategy.resolveForeignKey(entity, field, value, dataStore, fieldNameResolver);
        } else {
            context.reflectionService().setValue(entity, field, value);
        }
    }

    public static <FieldType> FormDialogPayload<FieldType> empty() {
        return new FormDialogPayload<>(null, Collections.emptyMap(), Collections.emptyMap());
    }

    public static <FieldType> FormDialogPayload<FieldType> forEntity(@Nullable Object entityId) {
        return new FormDialogPayload<>(entityId, Collections.emptyMap(), Collections.emptyMap());
    }

    public static <FieldType> FormDialogPayload<FieldType> withField(FieldType field, Object value) {
        return FormDialogPayload.<FieldType>builder().field(field, value).build();
    }

    public static <FieldType> FormDialogPayload<FieldType> withFields(Map<FieldType, Object> initialFieldValues) {
        return new FormDialogPayload<>(null, initialFieldValues != null ? initialFieldValues : Collections.emptyMap(), Collections.emptyMap());
    }

    public static <FieldType> Builder<FieldType> builder() {
        return new Builder<>();
    }

    public static final class Builder<FieldType> {
        private Object entityId;
        private final Map<FieldType, Object> initialFieldValues = new LinkedHashMap<>();
        private final Map<FieldType, Object> defaultValues = new LinkedHashMap<>();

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

        /**
         * Starts a new record with the values the list it is created in filters by. The user can change or clear them,
         * and the record then doesn't appear there. Filters by period or by part of a text don't name a single value.
         */
        public Builder<FieldType> matching(@Nullable List<RouteFilter<FieldType>> filters) {
            if (filters != null) {
                filters.stream()
                        .filter(filter -> !(filter instanceof ContainsRouteFilter<?> || filter instanceof PeriodRouteFilter<?> || filter instanceof OrRouteFilter<?>))
                        .filter(filter -> !(filter instanceof ComparisonRouteFilter<?> comparison) || comparison.operator() == ComparisonRouteFilter.Operator.EQUALS)
                        .filter(filter -> filter.value() != null)
                        .forEach(filter -> defaultValues.put(filter.field(), filter.value()));
            }
            return this;
        }

        public FormDialogPayload<FieldType> build() {
            return new FormDialogPayload<>(entityId, initialFieldValues, defaultValues);
        }
    }
}
