package com.github.appreciated.vortex_forge.core.service.api;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.fields.*;

/** Type of a published value, from which API modules derive their schemas. */
public enum ApiFieldType {
    ID("a valid id"),
    TEXT("text"),
    INTEGER("a whole number"),
    DOUBLE("a number"),
    DECIMAL("a number"),
    BOOLEAN("true or false"),
    DATE("a date such as 2026-01-31"),
    DATE_TIME("a date and time such as 2026-01-31T13:45:00"),
    SELECT("one of the available options"),
    SELECT_LIST("a list of available options"),
    REFERENCE("the id of an existing record"),
    FILE("a file");

    private final String expected;

    ApiFieldType(String expected) {
        this.expected = expected;
    }

    String expected() {
        return expected;
    }

    /** Returns null for fields that cannot be published, such as passwords. */
    static ApiFieldType of(Field<?, ?, ?> field) {
        return switch (field) {
            case NumericIdField<?, ?, ?> f -> ID;
            case StringIdField<?, ?, ?> f -> ID;
            case TextField<?, ?, ?> f -> TEXT;
            case TextAreaField<?, ?, ?> f -> TEXT;
            case MarkDownField<?, ?, ?> f -> TEXT;
            case EmailField<?, ?, ?> f -> TEXT;
            case IntegerField<?, ?, ?> f -> INTEGER;
            case DoubleField<?, ?, ?> f -> DOUBLE;
            case BigDecimalField<?, ?, ?> f -> DECIMAL;
            case CheckboxField<?, ?, ?> f -> BOOLEAN;
            case SwitchField<?, ?, ?> f -> BOOLEAN;
            case DateField<?, ?, ?> f -> DATE;
            case DateTimePickerField<?, ?, ?> f -> DATE_TIME;
            case SelectField<?, ?, ?> f -> SELECT;
            case MultiSelectValueField<?, ?, ?> f -> SELECT_LIST;
            case ReferenceField<?, ?, ?> f -> REFERENCE;
            case FileField<?, ?, ?> f -> FILE;
            case ImageField<?, ?, ?> f -> FILE;
            case PdfField<?, ?, ?> f -> FILE;
            case VideoField<?, ?, ?> f -> FILE;
            default -> null;
        };
    }
}
