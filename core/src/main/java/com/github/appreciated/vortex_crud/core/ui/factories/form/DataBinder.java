package com.github.appreciated.vortex_crud.core.ui.factories.form;

import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.security.PasswordHasher;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.components.NumericIdTextField;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;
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
        Binder.BindingBuilder<Object, String> builder = binder.forField((HasValue<?, String>) component);
        if (field.required() && reflectionService.getId(entity) == null) {
            builder = builder.asRequired();
        }
        if (field.validators() != null) {
            for (Validator<?> validator : field.validators()) {
                builder = builder.withValidator((password, context) ->
                        password.isEmpty() ? ValidationResult.ok() : ((Validator<String>) validator).apply(password, context));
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
        if (component instanceof NumericIdTextField) {
            Binder.BindingBuilder<Object, String> builder = binder.forField((HasValue<?, String>) component);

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
        } else if (component instanceof Checkbox && (modelFieldType == Integer.class || modelFieldType == int.class)) {
            Binder.BindingBuilder<Object, Boolean> builder = binder.forField((HasValue<?, Boolean>) component);
            if (field.required()) {
                builder = builder.asRequired();
            }
            if (field.validators() != null && !field.validators().isEmpty()) {
                for (Validator<?> validator : field.validators()) {
                    builder = builder.withValidator((Validator<Boolean>) validator);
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
                    entity1 -> (Integer) reflectionService.getValue(entity1, fieldName),
                    (entity1, val) -> reflectionService.setValue(entity1, fieldName, val)
            );
        } else if (component instanceof NumberField && (modelFieldType == Float.class || modelFieldType == float.class)) {
            Binder.BindingBuilder<Object, Double> builder = binder.forField((HasValue<?, Double>) component);
            if (field.required()) {
                builder = builder.asRequired();
            }
            if (field.validators() != null && !field.validators().isEmpty()) {
                for (Validator<?> validator : field.validators()) {
                    builder = builder.withValidator((Validator<Double>) validator);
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
                    entity1 -> (Float) reflectionService.getValue(entity1, fieldName),
                    (entity1, val) -> reflectionService.setValue(entity1, fieldName, val)
            );
        } else {
            // Standard binding for other components
            Binder.BindingBuilder<Object, Object> builder = (Binder.BindingBuilder<Object, Object>) binder.forField((HasValue<?, ?>) component);

            if (fieldName instanceof String propertyName) {
                builder = builder.withValidator(new BeanValidator(entity.getClass(), propertyName));
            }
            if (field.required() && component instanceof HasValue) {
                builder = builder.asRequired();
            }

            // Apply custom validators if present
            if (field.validators() != null && !field.validators().isEmpty()) {
                for (Validator<?> validator : field.validators()) {
                    builder = builder.withValidator((Validator<Object>) validator);
                }
            }

            builder.bind(
                    entity1 -> reflectionService.getValue(entity1, fieldName),
                    (entity1, o) -> reflectionService.setValue(entity1, fieldName, o)
            );
        }
    }
}
