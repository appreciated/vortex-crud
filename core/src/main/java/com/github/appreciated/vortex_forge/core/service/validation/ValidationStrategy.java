package com.github.appreciated.vortex_forge.core.service.validation;

import java.lang.reflect.Field;

/**
 * Strategy interface for validating configuration objects during traversal.
 * Implementations can define specific validation logic for different aspects
 * of the configuration (e.g., i18n keys, field configurations, etc.).
 */
@FunctionalInterface
public interface ValidationStrategy {
    /**
     * Validates a value encountered during configuration traversal.
     *
     * @param value The value to validate
     * @param fieldName The name of the field containing the value
     * @param context The context where the value was found (e.g., class name)
     */
    void validate(Object value, String fieldName, String context);

    /**
     * Validates a field value with access to the declaring {@link Field} metadata
     * (for example, to inspect annotations such as {@code @I18nKey}).
     */
    default void validate(Object owner, Field field, Object value, String context) {
        validate(value, field.getName(), context);
    }
}
