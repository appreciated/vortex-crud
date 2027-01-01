package com.github.appreciated.vortex_forge.core.service.validation;

import com.github.appreciated.vortex_forge.core.config.model.SearchTarget;
import com.github.appreciated.vortex_forge.core.config.model.FormElement;
import com.github.appreciated.vortex_forge.core.config.model.StoryMapRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.FilterToggle;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.FormSection;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_forge.core.config.model.CollectionConfiguration;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.fields.PasswordField;
import com.github.appreciated.vortex_forge.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_forge.core.entity.reflection.FieldTypeValidator;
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
    public void validate(Object owner, java.lang.reflect.Field property, Object value, String context) {
        if (owner instanceof RouteRenderer<?, ?, ?> route) {
            validateNamedFields(dataStoreOf(route, property.getName()), property, value, context + "." + property.getName());
        }
        if (owner instanceof SearchTarget<?, ?, ?> target && target.route().dataStoreInstance() != null) {
            Class<?> model = target.route().dataStoreInstance().getModelClass();
            if ("titleField".equals(property.getName())) {
                validateFieldExists(model, value, context + ".titleField");
            } else if ("descriptionFields".equals(property.getName()) && value instanceof Collection<?> fields) {
                fields.forEach(field -> validateFieldExists(model, field, context + ".descriptionFields"));
            }
        }
        validate(value, property.getName(), context);
    }

    private DataStoreConfig<?, ?, ?> dataStoreOf(RouteRenderer<?, ?, ?> route, String property) {
        if (route instanceof StoryMapRoute<?, ?, ?> map) {
            if (property.startsWith("backbone")) {
                return map.backboneDataStoreConfig();
            }
            if (property.startsWith("slice")) {
                return map.sliceDataStoreConfig();
            }
        }
        return route.dataStoreConfig();
    }

    /** Reports fields the records of the route don't have, and form elements that no field is configured for. */
    private void validateNamedFields(DataStoreConfig<?, ?, ?> config, java.lang.reflect.Field property, Object value, String context) {
        if (config == null || config.dataStoreInstance() == null) {
            return;
        }
        Class<?> model = config.dataStoreInstance().getModelClass();
        if ("FieldType".equals(property.getGenericType().getTypeName())) {
            validateFieldExists(model, value, context);
        } else if (value instanceof Collection<?> items) {
            validateElementCollection(config, model, property.getName(), items, context);
        }
    }

    private void validateElementCollection(DataStoreConfig<?, ?, ?> config, Class<?> model, String propertyName, Collection<?> items, String context) {
        for (Object item : items) {
            if (item instanceof RouteFilter<?> filter) {
                validateFieldExists(model, filter.field(), context);
            } else if (item instanceof FilterToggle<?> toggle) {
                validateFieldExists(model, toggle.filter().field(), context);
            } else if (item instanceof FormSection<?> section) {
                if (section.elements() != null) {
                    validateElementCollection(config, model, propertyName, section.elements(), context);
                }
            } else if (item instanceof InternalFormElement<?> element && !(item instanceof CollectionConfiguration<?, ?, ?>)) {
                if (("fields".equals(propertyName) || "contextFields".equals(propertyName))
                        && config.fields() != null && !config.fields().containsKey(element.field())) {
                    errors.add("The form element '%s' in %s has no field configured in its datastore".formatted(element.field(), context));
                } else {
                    validateFieldExists(model, element.field(), context);
                }
                if (element instanceof FormElement<?, ?, ?> withForm && withForm.createForm() != null) {
                    validateCreateForm(config, withForm, context);
                }
                if (element.avatarImageField() != null) {
                    validateFieldExists(model, element.avatarImageField(), context);
                }
            }
        }
    }

    private void validateCreateForm(DataStoreConfig<?, ?, ?> config, FormElement<?, ?, ?> element, String context) {
        Object field = config.fields() == null ? null : config.fields().get(element.field());
        if (!(field instanceof ReferenceField<?, ?, ?> reference)) {
            errors.add("The form element '%s' in %s has a createForm, but is not a reference".formatted(element.field(), context));
        } else if (reference.dataStore() != null && element.createForm().dataStoreConfig().dataStoreInstance().getModelClass() != reference.dataStore().getModelClass()) {
            errors.add("The createForm of '%s' in %s creates other records than the field refers to".formatted(element.field(), context));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void validateFieldExists(Class<?> model, Object field, String context) {
        if (fieldTypeValidator == null || model == null || field == null) {
            return;
        }
        try {
            if (!((FieldTypeValidator) fieldTypeValidator).hasField(model, field)) {
                errors.add("The field '%s' in %s doesn't exist in %s".formatted(field, context, model.getSimpleName()));
            }
        } catch (ClassCastException ignored) {
            // A custom datastore may identify its fields in another way
        }
    }

    @Override
    public void validate(Object value, String fieldName, String context) {
        if (value instanceof DataStoreConfig<?, ?, ?> dataStoreConfig) {
            validateDataStoreFieldTypes(dataStoreConfig, context);
        }
        else if (value instanceof ReferenceField<?, ?, ?> refField) {
            validateReferenceField(refField, fieldName, context);
        }
        else if ("fields".equals(fieldName) && value instanceof Map<?, ?>) {
            ((Map<?, ?>) value).forEach((key, field) -> {
                if (field instanceof ReferenceField<?, ?, ?> refField) {
                    validateReferenceField(refField, String.valueOf(key), context);
                }
            });
        }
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
                var history = dataStoreConfig.dataStoreInstance().history();
                if (history != null && fieldConfig instanceof PasswordField<?, ?, ?> && !history.hidesValuesOf(rawValidator.nameOf(fieldKey))) {
                    errors.add("The audit log would store the password '%s' of %s. Exclude it with withoutValuesOf"
                            .formatted(rawValidator.nameOf(fieldKey), modelClass == null ? "a datastore" : modelClass.getSimpleName()));
                }
                if (modelClass != null && !rawValidator.hasField(modelClass, fieldKey)) {
                    errors.add("The field '%s' of a datastore doesn't exist in %s".formatted(fieldKey, modelClass.getSimpleName()));
                } else if (!rawValidator.isCompatible(modelClass, fieldKey, fieldConfig)) {
                    Class<?> actualType = rawValidator.getFieldType(modelClass, fieldKey);
                    Collection<Class<?>> expectedTypes = rawValidator.getExpectedTypes(fieldConfig);
                    String message = rawValidator.formatMismatchMessage(fieldKey, actualType, fieldConfig, expectedTypes);
                    String error = String.format("Startup field type validation failed (model=%s, context=%s): %s",
                            modelClass != null ? modelClass.getSimpleName() : "unknown",
                            context,
                            message);
                    errors.add(error);
                }
            } catch (ClassCastException ignored) {
                // Validator FieldType does not match this DataStoreConfig's FieldType (e.g. custom data store)
            }
        }
    }

    private void validateReferenceField(ReferenceField<?, ?, ?> refField, String fieldName, String context) {
        String fullContext = context + "." + fieldName;

        if (refField.dataStore() == null) {
            String error = String.format("ReferenceField '%s' has no dataStore configured. Context: %s", fieldName, fullContext);
            errors.add(error);
        }

        if (refField.dataStore() != null) {
            Class<?> model = refField.dataStore().getModelClass();
            validateFieldExists(model, refField.orderField(), fullContext);
            if (refField.searchFields() != null) {
                refField.searchFields().forEach(field -> validateFieldExists(model, field, fullContext));
            }
        }

        if (refField.search() != null && refField.dependsOn() != null) {
            errors.add("ReferenceField '%s' has an own search, which can't consider dependsOn. Context: %s".formatted(fieldName, fullContext));
        }

        if (refField.searchField() == null) {
            LOGGER.warn("ReferenceField '{}' has no filterField configured. This may cause issues with searching. Context: {}",
                    fieldName, fullContext);
        }

        if (refField.children() == null || refField.children().isEmpty()) {
            LOGGER.warn("ReferenceField '{}' has no children fields configured. This may cause display issues. Context: {}",
                    fieldName, fullContext);
        }

        if (refField.field() == null) {
            LOGGER.warn("ReferenceField '{}' has no field configured. Context: {}",
                    fieldName, fullContext);
        }
    }
}
