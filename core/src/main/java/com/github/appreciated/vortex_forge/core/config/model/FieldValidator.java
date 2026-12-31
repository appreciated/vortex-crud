package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.vaadin.flow.data.binder.ValidationResult;
import com.vaadin.flow.data.binder.Validator;
import com.vaadin.flow.data.binder.ValueContext;
import com.vaadin.flow.function.SerializablePredicate;

import java.util.function.BiFunction;

/** Validator for {@link Field#validators()} whose message is a text key, translated for the user who entered the value. */
public record FieldValidator<T>(SerializablePredicate<T> accepts, @I18nKey String key, Object... parameters)
        implements Validator<T>, ValidatableConfiguration {

    /** Needs the text {@code validation.max-length} with the limit as {@code {0}}. */
    public static FieldValidator<String> maxLength(int limit) {
        return new FieldValidator<>(value -> value == null || value.length() <= limit, "validation.max-length", limit);
    }

    @Override
    public ValidationResult apply(T value, ValueContext context) {
        return accepts.test(value) ? ValidationResult.ok()
                : ValidationResult.error(context.getComponent().map(component -> component.getTranslation(key, parameters)).orElse(key));
    }

    /** The message for callers without a component. */
    public String message(BiFunction<String, Object[], String> translator) {
        return translator.apply(key, parameters);
    }
}
