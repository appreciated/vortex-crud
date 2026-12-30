package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Cross-field, conditional, or uniqueness validator executed on a bound entity before saving
 * a {@link FormRoute}. Throw {@link HookValidationException#forFieldKey} to highlight a specific
 * field with a translated error message.
 */
@FunctionalInterface
public interface FormValidator<ModelClass, FieldType> {

    void validate(ModelClass entity, ReflectionService<FieldType> reflection);

    /** Ensures {@code endField} is not before {@code startField} when both values are present. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    static <ModelClass, FieldType> FormValidator<ModelClass, FieldType> afterOrEqual(
            FieldType endField, FieldType startField, String messageKey) {
        return (entity, reflection) -> {
            Object start = reflection.getValue(entity, startField);
            Object end = reflection.getValue(entity, endField);
            if (start instanceof Comparable s && end instanceof Comparable e && e.compareTo(s) < 0) {
                throw HookValidationException.forFieldKey(endField, messageKey);
            }
        };
    }

    /** Requires {@code field} to be non-null and non-blank whenever {@code condition} holds. */
    static <ModelClass, FieldType> FormValidator<ModelClass, FieldType> requiredWhen(
            FieldType field, Predicate<ModelClass> condition, String messageKey) {
        return (entity, reflection) -> {
            if (!condition.test(entity)) {
                return;
            }
            Object value = reflection.getValue(entity, field);
            if (value == null || (value instanceof String s && s.isBlank())) {
                throw HookValidationException.forFieldKey(field, messageKey);
            }
        };
    }

    /** Requires {@code requiredField} to be non-null and non-blank whenever {@code conditionField} equals {@code expectedValue}. */
    static <ModelClass, FieldType> FormValidator<ModelClass, FieldType> requiredWhen(
            FieldType conditionField, Object expectedValue, FieldType requiredField, String messageKey) {
        return (entity, reflection) -> {
            if (!Objects.equals(reflection.getValue(entity, conditionField), expectedValue)) {
                return;
            }
            Object value = reflection.getValue(entity, requiredField);
            if (value == null || (value instanceof String s && s.isBlank())) {
                throw HookValidationException.forFieldKey(requiredField, messageKey);
            }
        };
    }

    /** Verifies that no other record in {@code dataStore} already holds the same value for {@code field}. */
    static <ModelClass, FieldType> FormValidator<ModelClass, FieldType> unique(
            VortexCrudDataStore<FieldType, ModelClass> dataStore, FieldType field, String messageKey) {
        return (entity, reflection) -> {
            Object value = reflection.getValue(entity, field);
            if (value == null || (value instanceof String s && s.isBlank())) {
                return;
            }
            Object currentId = reflection.getId(entity);
            List<ModelClass> matches = dataStore.getRecordsFromTableWhereColumnEquals(field, value, 0, 2);
            boolean duplicate = matches.stream().anyMatch(other -> !Objects.equals(reflection.getId(other), currentId));
            if (duplicate) {
                throw HookValidationException.forFieldKey(field, messageKey);
            }
        };
    }
}
