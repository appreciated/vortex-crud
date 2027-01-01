package com.github.appreciated.vortex_forge.core.entity.reflection;

import com.github.appreciated.vortex_forge.core.config.model.Field;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service that validates compatibility between UI field types and model field types.
 * This helps prevent ClassCastException errors during binding by checking that the
 * field factory's expected type matches the actual type in the model.
 *
 * @param <FieldType> The field type (String for JPA, TableField for jOOQ)
 */
public interface FieldTypeValidator<FieldType> {

    /**
     * Gets the Java type of a field in the model.
     *
     * @param modelClass The model class or instance
     * @param fieldName  The field name/identifier
     * @return The Java class of the field, or null if it cannot be determined
     */
    Class<?> getFieldType(Object modelClass, FieldType fieldName);

    /**
     * Whether the model has the field. Without a model that can be inspected the answer is yes.
     */
    /** The name of the column or property, as in the history of a record. */
    default String nameOf(FieldType field) {
        return String.valueOf(field);
    }

    default boolean hasField(Class<?> modelClass, FieldType fieldName) {
        return getFieldType(modelClass, fieldName) != null;
    }

    /**
     * Gets the expected Java type(s) for a field factory.
     * Some field factories may accept multiple types (e.g., Integer, Long for numeric fields).
     *
     * @param field The field configuration containing the factory
     * @return Collection of acceptable Java types for this field factory
     */
    default Collection<Class<?>> getExpectedTypes(Field<?, FieldType, ?> field) {
        if (field == null || field.factory() == null) {
            return List.of();
        }
        return field.factory().getExpectedJavaTypes();
    }

    /**
     * Validates that the model field type is compatible with the UI field factory.
     *
     * @param modelClass The model class or instance
     * @param fieldName  The field name/identifier
     * @param field      The field configuration
     * @return true if compatible, false otherwise
     */
    default boolean isCompatible(Object modelClass, FieldType fieldName, Field<?, FieldType, ?> field) {
        Class<?> actualType = getFieldType(modelClass, fieldName);
        Collection<Class<?>> expectedTypes = getExpectedTypes(field);
        return isTypeCompatible(actualType, expectedTypes);
    }

    /**
     * Validates field compatibility and throws an exception if incompatible.
     *
     * @param modelClass The model class or instance
     * @param fieldName  The field name/identifier
     * @param field      The field configuration
     * @throws FieldTypeMismatchException if types are incompatible
     */
    default void validateOrThrow(Object modelClass, FieldType fieldName, Field<?, FieldType, ?> field) {
        Class<?> actualType = getFieldType(modelClass, fieldName);
        Collection<Class<?>> expectedTypes = getExpectedTypes(field);
        if (!isTypeCompatible(actualType, expectedTypes)) {
            throw new FieldTypeMismatchException(formatMismatchMessage(fieldName, actualType, field, expectedTypes));
        }
    }

    /**
     * Formats a clear, developer-friendly mismatch message.
     */
    default String formatMismatchMessage(FieldType fieldName,
                                         Class<?> actualType,
                                         Field<?, FieldType, ?> field,
                                         Collection<Class<?>> expectedTypes) {
        String formattedExpected = expectedTypes.stream()
                .map(Class::getSimpleName)
                .collect(Collectors.joining(", ", "[", "]"));
        String factoryName = (field != null && field.factory() != null)
                ? field.factory().getClass().getSimpleName()
                : "unknown";
        return String.format(
                "Field type mismatch for field '%s': " +
                        "Model field type is '%s', but UI field factory '%s' expects one of: %s",
                fieldName,
                actualType != null ? actualType.getSimpleName() : "unknown",
                factoryName,
                formattedExpected
        );
    }

    private boolean isTypeCompatible(Class<?> actualType, Collection<Class<?>> expectedTypes) {
        if (actualType == null || expectedTypes == null || expectedTypes.isEmpty()) {
            return true;
        }
        for (Class<?> expectedType : expectedTypes) {
            if (expectedType.isAssignableFrom(actualType) || isPrimitiveCompatible(expectedType, actualType)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks if a primitive type and its wrapper are compatible.
     */
    default boolean isPrimitiveCompatible(Class<?> type1, Class<?> type2) {
        if (type1.isPrimitive() || type2.isPrimitive()) {
            return (type1 == int.class && type2 == Integer.class) ||
                    (type1 == Integer.class && type2 == int.class) ||
                    (type1 == long.class && type2 == Long.class) ||
                    (type1 == Long.class && type2 == long.class) ||
                    (type1 == double.class && type2 == Double.class) ||
                    (type1 == Double.class && type2 == double.class) ||
                    (type1 == float.class && type2 == Float.class) ||
                    (type1 == Float.class && type2 == float.class) ||
                    (type1 == boolean.class && type2 == Boolean.class) ||
                    (type1 == Boolean.class && type2 == boolean.class) ||
                    (type1 == char.class && type2 == Character.class) ||
                    (type1 == Character.class && type2 == char.class) ||
                    (type1 == byte.class && type2 == Byte.class) ||
                    (type1 == Byte.class && type2 == byte.class) ||
                    (type1 == short.class && type2 == Short.class) ||
                    (type1 == Short.class && type2 == short.class);
        }
        return false;
    }

    /**
     * Exception thrown when a field type mismatch is detected.
     */
    class FieldTypeMismatchException extends RuntimeException {
        public FieldTypeMismatchException(String message) {
            super(message);
        }
    }
}
