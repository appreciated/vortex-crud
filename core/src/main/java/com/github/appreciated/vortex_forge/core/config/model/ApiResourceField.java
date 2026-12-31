package com.github.appreciated.vortex_forge.core.config.model;

/**
 * A field that an {@link ApiResource} publishes.
 *
 * @param name public name, or null to use the name of the column or property
 */
public record ApiResourceField<FieldType>(FieldType field, String name, boolean readOnly) {

    public static <FieldType> ApiResourceField<FieldType> of(FieldType field) {
        return new ApiResourceField<>(field, null, false);
    }

    public static <FieldType> ApiResourceField<FieldType> of(FieldType field, String name) {
        return new ApiResourceField<>(field, name, false);
    }

    public static <FieldType> ApiResourceField<FieldType> readOnly(FieldType field, String name) {
        return new ApiResourceField<>(field, name, true);
    }
}
