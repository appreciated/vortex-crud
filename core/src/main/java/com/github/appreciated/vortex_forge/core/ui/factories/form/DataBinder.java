package com.github.appreciated.vortex_forge.core.ui.factories.form;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.security.PasswordHasher;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.components.NumericIdTextField;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;
import com.github.appreciated.vortex_forge.core.config.model.fields.SliderField;
import com.github.appreciated.vortex_forge.core.config.model.fields.SwitchField;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.Result;
import com.vaadin.flow.data.binder.ValidationResult;
import com.vaadin.flow.data.binder.Validator;
import com.vaadin.flow.data.binder.ValueContext;
import com.vaadin.flow.data.converter.Converter;
import com.vaadin.flow.data.validator.BeanValidator;
import org.springframework.stereotype.Service;

@Service
public class DataBinder<ModelClass, FieldType, RepositoryType> {

    /** Never shows the stored hash. An empty field keeps the current password. */
    @SuppressWarnings("unchecked")
    public void bindNewPassword(Component component,
                                FieldType fieldName,
                                Field<ModelClass, FieldType, RepositoryType> field,
                                Object entity,
                                Binder<Object> binder,
                                ReflectionService<FieldType> reflectionService,
                                PasswordHasher passwordHasher) {
        Object currentHash = reflectionService.getValue(entity, fieldName);
        Binder.BindingBuilder<Object, String> builder = binder.forField((HasValue<?, String>) requireHasValue(component, fieldName));
        if (field.required() && reflectionService.getId(entity) == null) {
            builder = builder.asRequired();
        }
        if (field.validators() != null) {
            for (Validator<?> validator : field.validators()) {
                Validator<String> checked = checkedValidator(validator, fieldName, component);
                builder = builder.withValidator((password, context) ->
                        password.isEmpty() ? ValidationResult.ok() : checked.apply(password, context));
            }
        }
        builder.bind(user -> "", (user, password) ->
                reflectionService.setValue(user, fieldName, password.isEmpty() ? currentHash : passwordHasher.hash(password)));
    }

    public void bindComponent(Component component,
                              FieldType fieldName,
                              Field<ModelClass, FieldType, RepositoryType> field,
                              Object entity,
                              Binder<Object> binder,
                              ReflectionService<FieldType> reflectionService) {
        bindComponent(component, fieldName, field, entity, binder, reflectionService, null);
    }

    @SuppressWarnings("unchecked")
    public void bindComponent(Component component,
                              FieldType fieldName,
                              Field<ModelClass, FieldType, RepositoryType> field,
                              Object entity,
                              Binder<Object> binder,
                              ReflectionService<FieldType> reflectionService,
                              Class<?> modelFieldType) {
        HasValue<?, ?> hasValue = requireHasValue(component, fieldName);
        if (component instanceof NumericIdTextField) {
            Binder.BindingBuilder<Object, String> builder = binder.forField((HasValue<?, String>) hasValue);

            Converter<String, Object> numericConverter = new Converter<String, Object>() {
                @Override
                public Result<Object> convertToModel(String value, ValueContext context) {
                    // Read-only field, conversion to model not needed
                    return Result.ok(value);
                }

                @Override
                public String convertToPresentation(Object value, ValueContext context) {
                    return value == null ? "" : value.toString();
                }
            };

            builder.withConverter(numericConverter).bind(
                    entity1 -> reflectionService.getValue(entity1, fieldName),
                    (entity1, o) -> {
                    } // Read-only, no need to set
            );
        } else if ((component instanceof Checkbox || component instanceof SwitchField.SwitchComponent) && (modelFieldType == Integer.class || modelFieldType == int.class)) {
            Binder.BindingBuilder<Object, Boolean> builder = binder.forField((HasValue<?, Boolean>) hasValue);
            if (field.required()) {
                builder = builder.asRequired();
            }
            if (field.validators() != null && !field.validators().isEmpty()) {
                for (Validator<?> validator : field.validators()) {
                    builder = builder.withValidator(checkedValidator(validator, fieldName, component));
                }
            }
            Converter<Boolean, Integer> boolToIntConverter = new Converter<>() {
                @Override
                public Result<Integer> convertToModel(Boolean value, ValueContext context) {
                    if (value == null) {
                        return Result.ok(modelFieldType == int.class ? 0 : null);
                    }
                    return Result.ok(value ? 1 : 0);
                }

                @Override
                public Boolean convertToPresentation(Integer value, ValueContext context) {
                    return value != null && value != 0;
                }
            };
            builder.withConverter(boolToIntConverter).bind(
                    entity1 -> requireValueType(reflectionService.getValue(entity1, fieldName), Integer.class, fieldName),
                    (entity1, val) -> reflectionService.setValue(entity1, fieldName, val)
            );
        } else if (component instanceof SliderField.RangeSliderField && (modelFieldType == Integer.class || modelFieldType == int.class)) {
            Binder.BindingBuilder<Object, Double> builder = binder.forField((HasValue<?, Double>) hasValue);
            if (field.required()) {
                builder = builder.asRequired();
            }
            if (field.validators() != null) {
                for (Validator<?> validator : field.validators()) {
                    builder = builder.withValidator(checkedValidator(validator, fieldName, component));
                }
            }
            builder.withConverter(
                    value -> value == null ? (modelFieldType == int.class ? (Integer) 0 : null) : (Integer) (int) Math.round(value),
                    (Integer value) -> value == null ? null : value.doubleValue()
            ).bind(
                    entity1 -> requireValueType(reflectionService.getValue(entity1, fieldName), Integer.class, fieldName),
                    (entity1, val) -> reflectionService.setValue(entity1, fieldName, val)
            );
        } else if (component instanceof NumberField && (modelFieldType == Float.class || modelFieldType == float.class)) {
            Binder.BindingBuilder<Object, Double> builder = binder.forField((HasValue<?, Double>) hasValue);
            if (field.required()) {
                builder = builder.asRequired();
            }
            if (field.validators() != null && !field.validators().isEmpty()) {
                for (Validator<?> validator : field.validators()) {
                    builder = builder.withValidator(checkedValidator(validator, fieldName, component));
                }
            }
            Converter<Double, Float> doubleToFloatConverter = new Converter<>() {
                @Override
                public Result<Float> convertToModel(Double value, ValueContext context) {
                    if (value == null) {
                        return Result.ok(modelFieldType == float.class ? 0f : null);
                    }
                    return Result.ok(value.floatValue());
                }

                @Override
                public Double convertToPresentation(Float value, ValueContext context) {
                    return value == null ? null : value.doubleValue();
                }
            };
            builder.withConverter(doubleToFloatConverter).bind(
                    entity1 -> requireValueType(reflectionService.getValue(entity1, fieldName), Float.class, fieldName),
                    (entity1, val) -> reflectionService.setValue(entity1, fieldName, val)
            );
        } else {
            Binder.BindingBuilder<Object, Object> builder = (Binder.BindingBuilder<Object, Object>) binder.forField(hasValue);

            if (fieldName instanceof String propertyName) {
                builder = builder.withValidator(new BeanValidator(entity.getClass(), propertyName));
            }
            if (field.required()) {
                builder = builder.asRequired();
            }

            if (field.validators() != null && !field.validators().isEmpty()) {
                for (Validator<?> validator : field.validators()) {
                    builder = builder.withValidator(checkedValidator(validator, fieldName, component));
                }
            }

            builder.bind(
                    entity1 -> reflectionService.getValue(entity1, fieldName),
                    (entity1, o) -> reflectionService.setValue(entity1, fieldName, o)
            );
        }
    }

    private HasValue<?, ?> requireHasValue(Component component, FieldType fieldName) {
        if (component instanceof HasValue<?, ?> hasValue) {
            return hasValue;
        }
        throw new IllegalStateException("Field '" + fieldName + "' produced component "
                + (component == null ? "null" : component.getClass().getSimpleName())
                + ", which does not implement HasValue and cannot be bound to a form");
    }

    private <T> T requireValueType(Object value, Class<T> expectedType, FieldType fieldName) {
        if (value == null || expectedType.isInstance(value)) {
            return expectedType.cast(value);
        }
        throw new IllegalStateException("Field '" + fieldName + "' expected a " + expectedType.getSimpleName()
                + " value, but got " + value.getClass().getSimpleName());
    }

    @SuppressWarnings("unchecked")
    private <T> Validator<T> checkedValidator(Validator<?> validator, FieldType fieldName, Component component) {
        Validator<T> typed = (Validator<T>) validator;
        return (value, context) -> {
            try {
                return typed.apply(value, context);
            } catch (ClassCastException mismatch) {
                String actualType = value == null ? "null" : value.getClass().getSimpleName();
                throw new IllegalStateException("Validator on field '" + fieldName + "' expects a different value type than "
                        + component.getClass().getSimpleName() + " produces (" + actualType + ")", mismatch);
            }
        };
    }
}
