package com.github.appreciated.vortex_crud.core.service.api;

import com.github.appreciated.vortex_crud.core.config.model.FieldValidator;
import com.github.appreciated.vortex_crud.core.config.model.fields.EmailField;
import com.github.appreciated.vortex_crud.core.config.model.fields.MultiSelectValueField;
import com.github.appreciated.vortex_crud.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_crud.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.data.binder.ValidationResult;
import com.vaadin.flow.data.binder.Validator;
import com.vaadin.flow.data.binder.ValueContext;
import com.vaadin.flow.data.validator.BeanValidator;
import com.vaadin.flow.data.validator.EmailValidator;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.util.ClassUtils;
import org.springframework.util.NumberUtils;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/** Converts between stored values and plain API values, and applies the field rules that forms apply. */
class ApiValueConverter<ModelClass, FieldType, RepositoryType> {

    private final VortexCrudContext<ModelClass, FieldType, RepositoryType> context;

    ApiValueConverter(VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        this.context = context;
    }

    /** Returns only strings, numbers, booleans and lists of strings. */
    Object toPlain(ApiAttribute<ModelClass, FieldType, RepositoryType> attribute, Object value) {
        if (value == null) {
            return null;
        }
        return switch (attribute.type()) {
            case ID, INTEGER, DOUBLE, DECIMAL -> value instanceof Number ? value : value.toString();
            case TEXT, FILE, DATE, DATE_TIME -> value.toString();
            case BOOLEAN -> value instanceof Number number ? number.intValue() != 0 : value;
            case SELECT -> optionName(value);
            case SELECT_LIST -> ((Collection<?>) value).stream().map(ApiValueConverter::optionName).sorted().toList();
            case REFERENCE -> {
                var target = ((ReferenceField<?, ?, ?>) attribute.field()).dataStore();
                Object id = target.getModelClass().isInstance(value) ? context.reflectionService().getId(value) : value;
                yield id instanceof Number ? id : String.valueOf(id);
            }
        };
    }

    /**
     * Converts an API value to the value a form would hold.
     *
     * @throws IllegalArgumentException with a message for the client if the value doesn't fit the field
     */
    Object toFormValue(ApiAttribute<ModelClass, FieldType, RepositoryType> attribute, Object input) {
        if (input == null) {
            return null;
        }
        try {
            return switch (attribute.type()) {
                case TEXT -> (String) input;
                case INTEGER -> new BigDecimal(input.toString()).intValueExact();
                case DOUBLE -> new BigDecimal(input.toString()).doubleValue();
                case DECIMAL -> new BigDecimal(input.toString());
                case BOOLEAN -> parseBoolean(input);
                case DATE -> LocalDate.parse(input.toString());
                case DATE_TIME -> LocalDateTime.parse(input.toString());
                case SELECT -> option(((SelectField<?, ?, ?>) attribute.field()).values(), input);
                case SELECT_LIST -> options(((MultiSelectValueField<?, ?, ?>) attribute.field()).values(), (Collection<?>) input);
                case REFERENCE -> reference((ReferenceField<?, ?, ?>) attribute.field(), input);
                case ID, FILE -> throw new IllegalArgumentException();
            };
        } catch (IllegalArgumentException | ArithmeticException | DateTimeException | ClassCastException e) {
            throw new IllegalArgumentException("must be " + attribute.type().expected(), e);
        }
    }

    /** References are compared by id, also if the entity holds the referenced record. */
    Object toFilterValue(ApiAttribute<ModelClass, FieldType, RepositoryType> attribute, Object input) {
        return attribute.field() instanceof ReferenceField<?, ?, ?> reference
                ? reference.dataStore().parseId(input.toString())
                : toModel(attribute, toFormValue(attribute, input));
    }

    Object toModel(ApiAttribute<ModelClass, FieldType, RepositoryType> attribute, Object formValue) {
        if (formValue == null || attribute.modelType() == null) {
            return formValue;
        }
        Class<?> modelType = ClassUtils.resolvePrimitiveIfNecessary(attribute.modelType());
        if (Number.class.isAssignableFrom(modelType)) {
            Object number = formValue instanceof Boolean flag ? (flag ? 1 : 0) : formValue;
            return number instanceof Number n ? NumberUtils.convertNumberToTargetClass(n, modelType.asSubclass(Number.class)) : number;
        }
        return formValue;
    }

    /** Applies the same rules as the form binding: bean validation, required and the configured validators. */
    @SuppressWarnings("unchecked")
    Optional<String> validate(ApiAttribute<ModelClass, FieldType, RepositoryType> attribute, Object formValue, Class<?> modelClass) {
        Object value = formValue == null && attribute.type() == ApiFieldType.TEXT ? "" : formValue;
        if (isEmpty(value) && (attribute.required() || attribute.modelType() != null && attribute.modelType().isPrimitive() && value == null)) {
            return Optional.of("is required");
        }
        List<Validator<Object>> validators = new ArrayList<>();
        if (attribute.key() instanceof String property) {
            validators.add(new BeanValidator(modelClass, property));
        }
        if (attribute.field() instanceof EmailField<?, ?, ?>) {
            validators.add((Validator<Object>) (Validator<?>) new EmailValidator("must be an email address", true));
        }
        if (attribute.field().validators() != null) {
            attribute.field().validators().forEach(validator -> validators.add((Validator<Object>) validator));
        }
        ValueContext valueContext = new ValueContext(LocaleContextHolder.getLocale());
        return validators.stream()
                .map(validator -> error(validator, validator.apply(value, valueContext)))
                .flatMap(Optional::stream)
                .findFirst();
    }

    private Optional<String> error(Validator<Object> validator, ValidationResult result) {
        if (!result.isError()) {
            return Optional.empty();
        }
        return Optional.of(!(validator instanceof FieldValidator<?> translated) ? result.getErrorMessage()
                : translated.message((key, parameters) -> context.translationService().getTranslation(key, LocaleContextHolder.getLocale(), parameters)));
    }

    /** An unchecked checkbox counts as empty, as it does in forms. */
    private boolean isEmpty(Object value) {
        return value == null || "".equals(value) || Boolean.FALSE.equals(value)
                || value instanceof Collection<?> collection && collection.isEmpty();
    }

    private boolean parseBoolean(Object input) {
        return switch (input.toString()) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException();
        };
    }

    static String optionName(Object option) {
        return option instanceof Enum<?> constant ? constant.name() : option.toString();
    }

    private Object option(String select, Object input) {
        return context.configService().configuration().selects().configs().get(select).keySet().stream()
                .map(Object.class::cast)
                .filter(option -> optionName(option).equals(input.toString()))
                .findFirst()
                .orElseThrow(IllegalArgumentException::new);
    }

    private Object options(String select, Collection<?> input) {
        LinkedHashSet<Object> options = new LinkedHashSet<>();
        input.forEach(item -> options.add(option(select, String.valueOf(item))));
        return options;
    }

    private Object reference(ReferenceField<?, ?, ?> field, Object input) {
        Object id = field.dataStore().parseId(input.toString());
        Object target = field.dataStore().getRecordById(id);
        if (target == null) {
            throw new IllegalArgumentException();
        }
        return context.referenceFieldValueStrategy().prepareValueForEntity(target, id, context.dataStoreUtil());
    }
}
