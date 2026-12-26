package com.github.appreciated.vortex_crud.core.service.validation;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_crud.core.entity.reflection.FieldTypeValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validation strategy for field configurations.
 * Validates that ReferenceField configurations are complete and that configured UI field factories
 * match their underlying model field types.
 */
public class FieldValidationStrategy implements ValidationStrategy {

    private static final Logger LOGGER = LoggerFactory.getLogger(FieldValidationStrategy.class);

    private final FieldTypeValidator<?> fieldTypeValidator;
    private final Set<DataStoreConfig<?, ?, ?>> validatedDataStores = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<String> errors = new ArrayList<>();

    public FieldValidationStrategy() {
        this(null);
    }

    public FieldValidationStrategy(FieldTypeValidator<?> fieldTypeValidator) {
        this.fieldTypeValidator = fieldTypeValidator;
    }

    public List<String> errors() {
        return Collections.unmodifiableList(errors);
    }

    @Override
    public void validate(Object value, String fieldName, String context) {
        // Validate field type compatibility for each DataStoreConfig at startup
        if (value instanceof DataStoreConfig<?, ?, ?> dataStoreConfig) {
            validateDataStoreFieldTypes(dataStoreConfig, context);
        }
        // Check if the value is a ReferenceField
        else if (value instanceof ReferenceField<?, ?, ?> refField) {
            validateReferenceField(refField, fieldName, context);
        }
        // Check if the value is a Map of fields
        else if ("fields".equals(fieldName) && value instanceof Map<?, ?>) {
            ((Map<?, ?>) value).forEach((key, field) -> {
                if (field instanceof ReferenceField<?, ?, ?> refField) {
                    validateReferenceField(refField, String.valueOf(key), context);
                }
            });
        }
        // Check if the value is a Collection of fields
        else if (value instanceof Collection<?>) {
            int index = 0;
            for (Object item : (Collection<?>) value) {
                if (item instanceof ReferenceField<?, ?, ?> refField) {
                    validateReferenceField(refField, fieldName + "[" + index + "]", context);
                }
                index++;
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void validateDataStoreFieldTypes(DataStoreConfig<?, ?, ?> dataStoreConfig, String context) {
        if (fieldTypeValidator == null || !validatedDataStores.add(dataStoreConfig)) {
            return;
        }
        if (dataStoreConfig.dataStoreInstance() == null || dataStoreConfig.fields() == null) {
            return;
        }
        Class<?> modelClass = dataStoreConfig.dataStoreInstance().getModelClass();
        FieldTypeValidator rawValidator = fieldTypeValidator;
        for (Map.Entry<?, ? extends Field<?, ?, ?>> entry : dataStoreConfig.fields().entrySet()) {
            Object fieldKey = entry.getKey();
            Field fieldConfig = entry.getValue();
            if (fieldKey == null || fieldConfig == null) {
                continue;
            }
            try {
                if (!rawValidator.isCompatible(modelClass, fieldKey, fieldConfig)) {
                    Class<?> actualType = rawValidator.getFieldType(modelClass, fieldKey);
                    Collection<Class<?>> expectedTypes = rawValidator.getExpectedTypes(fieldConfig);
                    String message = rawValidator.formatMismatchMessage(fieldKey, actualType, fieldConfig, expectedTypes);
                    String error = String.format("Startup field type validation failed (model=%s, context=%s): %s",
                            modelClass != null ? modelClass.getSimpleName() : "unknown",
                            context,
                            message);
                    errors.add(error);
                    LOGGER.error(error);
                }
            } catch (ClassCastException ignored) {
                // Validator FieldType does not match this DataStoreConfig's FieldType (e.g. custom data store)
            }
        }
    }

    private void validateReferenceField(ReferenceField<?, ?, ?> refField, String fieldName, String context) {
        String fullContext = context + "." + fieldName;

        // Check if dataStore is configured
        if (refField.dataStore() == null) {
            String error = String.format("ReferenceField '%s' has no dataStore configured. Context: %s", fieldName, fullContext);
            errors.add(error);
            LOGGER.error(error);
        }

        // Check if filterField is configured
        if (refField.searchField() == null) {
            LOGGER.warn("ReferenceField '{}' has no filterField configured. This may cause issues with searching. Context: {}",
                    fieldName, fullContext);
        }

        // Check if children fields are configured
        if (refField.children() == null || refField.children().isEmpty()) {
            LOGGER.warn("ReferenceField '{}' has no children fields configured. This may cause display issues. Context: {}",
                    fieldName, fullContext);
        }

        // Check if field is configured (the foreign key field itself)
        if (refField.field() == null) {
            LOGGER.warn("ReferenceField '{}' has no field configured. Context: {}",
                    fieldName, fullContext);
        }
    }
}
