package com.github.appreciated.vortex_forge.core.ui.factories.form;

import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.HasValue;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Inputs can't show every value exactly: a missing text looks like an empty one, and the browser drops microseconds.
 * Saving a form keeps such values as they were, unless the user changed them. Otherwise every save would alter fields
 * that nobody touched, which also shows up in the history.
 */
final class StoredValue<FieldType> {
    private final FieldType field;
    private final HasValue<?, ?> input;
    private final ReflectionService<FieldType> reflectionService;
    private Object record;
    private boolean exists;
    private Object original;

    StoredValue(FieldType field, HasValue<?, ?> input, ReflectionService<FieldType> reflectionService) {
        this.field = field;
        this.input = input;
        this.reflectionService = reflectionService;
    }

    Object read(Object record) {
        Object value = reflectionService.getValue(record, field);
        // The binder also reads while it writes, so only the first value of a record is the original
        if (this.record != record) {
            this.record = record;
            original = value;
            exists = reflectionService.getId(record) != null;
        }
        return value;
    }

    void write(Object record, Object value) {
        // New records get every value, because their columns may not allow null
        if (this.record == record && exists) {
            if (looksLike(reflectionService.getValue(record, field), value)) {
                return;
            }
            if (looksLike(original, value)) {
                reflectionService.setValue(record, field, original);
                return;
            }
        }
        reflectionService.setValue(record, field, value);
    }

    private boolean looksLike(Object stored, Object value) {
        return switch (stored) {
            case null -> value == null || input.isEmpty();
            case LocalDateTime time when value instanceof LocalDateTime shown ->
                    time.truncatedTo(ChronoUnit.MILLIS).equals(shown.truncatedTo(ChronoUnit.MILLIS));
            case LocalTime time when value instanceof LocalTime shown ->
                    time.truncatedTo(ChronoUnit.MILLIS).equals(shown.truncatedTo(ChronoUnit.MILLIS));
            default -> Objects.equals(stored, value);
        };
    }
}
