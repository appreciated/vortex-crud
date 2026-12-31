package com.github.appreciated.vortex_forge.core.entity.data_store;

import java.util.function.BiFunction;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exception thrown by {@link com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks}
 * (e.g., {@code beforeCreate} / {@code beforeUpdate}) when domain validation fails.
 * <p>
 * Form routes and dialogs catch this exception, display a user-facing error notification,
 * and mark any referenced field components invalid with their specific error messages.
 */
public class HookValidationException extends RuntimeException {

    private final Map<Object, String> fieldErrors;
    /** Null if the messages are plain text, otherwise they are i18n keys with these parameters. */
    private final transient Object[] keyParameters;
    /** The parameters of the field errors that are i18n keys. */
    private final transient Map<Object, Object[]> fieldParameters;
    private final boolean joinsFieldErrors;

    public HookValidationException(String message) {
        this(message, null);
    }

    public HookValidationException(String message, Map<Object, String> fieldErrors) {
        this(message, fieldErrors, null, Map.of(), false);
    }

    private HookValidationException(String message, Map<Object, String> fieldErrors, Object[] keyParameters,
                                    Map<Object, Object[]> fieldParameters, boolean joinsFieldErrors) {
        super(message);
        this.keyParameters = keyParameters;
        this.fieldParameters = fieldParameters;
        this.joinsFieldErrors = joinsFieldErrors;
        this.fieldErrors = fieldErrors != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors))
                : Collections.emptyMap();
    }

    public static HookValidationException of(String message) {
        return new HookValidationException(message);
    }

    public static HookValidationException forField(Object fieldKey, String message) {
        Map<Object, String> errors = new LinkedHashMap<>();
        errors.put(fieldKey, message);
        return new HookValidationException(message, errors);
    }

    /** Rejects with a text that is translated once a view shows it, so datastores don't need a locale. */
    public static HookValidationException ofKey(String i18nKey, Object... parameters) {
        return new HookValidationException(i18nKey, null, parameters, Map.of(), false);
    }

    public static HookValidationException forFieldKey(Object fieldKey, String i18nKey, Object... parameters) {
        return new HookValidationException(i18nKey, Map.of(fieldKey, i18nKey), parameters, Map.of(fieldKey, parameters), false);
    }

    /** Copy with plain texts for callers without a view. */
    public HookValidationException translated(BiFunction<String, Object[], String> translator) {
        Map<Object, String> translatedErrors = new LinkedHashMap<>();
        fieldErrors.forEach((field, message) -> translatedErrors.put(field, translate(message, fieldParameters.get(field), translator)));
        String message = joinsFieldErrors ? String.join("; ", translatedErrors.values()) : translate(getMessage(), keyParameters, translator);
        return new HookValidationException(message, translatedErrors);
    }

    /** The message in the language of the given component. */
    public String getMessage(com.vaadin.flow.component.Component component) {
        return translated(component::getTranslation).getMessage();
    }

    /** Tells the user why the change was rejected. */
    public void show(com.vaadin.flow.component.Component view) {
        var notification = com.vaadin.flow.component.notification.Notification.show(getMessage(view));
        notification.setPosition(com.vaadin.flow.component.notification.Notification.Position.TOP_CENTER);
        notification.addThemeVariants(com.vaadin.flow.component.notification.NotificationVariant.LUMO_ERROR);
    }

    private static String translate(String message, Object[] parameters, BiFunction<String, Object[], String> translator) {
        return parameters == null ? message : translator.apply(message, parameters);
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Map of field keys (e.g., JPA property name or jOOQ {@code TableField}) to their validation error messages.
     */
    public Map<Object, String> getFieldErrors() {
        return fieldErrors;
    }

    /**
     * Marks any matching {@link com.vaadin.flow.component.HasValidation} components in the given map
     * as invalid with their corresponding error messages.
     */
    public void applyToComponents(Map<?, com.vaadin.flow.component.Component> components) {
        if (components == null || fieldErrors.isEmpty()) {
            return;
        }
        fieldErrors.forEach((fieldKey, errorMessage) -> {
            com.vaadin.flow.component.Component component = components.get(fieldKey);
            if (component instanceof com.vaadin.flow.component.HasValidation hasValidation) {
                hasValidation.setInvalid(true);
                hasValidation.setErrorMessage(translate(errorMessage, fieldParameters.get(fieldKey), component::getTranslation));
            }
        });
    }

    /**
     * Clears previous validation error states on all {@link com.vaadin.flow.component.HasValidation} components.
     */
    public static void clearComponentErrors(Map<?, com.vaadin.flow.component.Component> components) {
        if (components == null) {
            return;
        }
        components.values().forEach(component -> {
            if (component instanceof com.vaadin.flow.component.HasValidation hasValidation) {
                hasValidation.setInvalid(false);
                hasValidation.setErrorMessage(null);
            }
        });
    }

    public static class Builder {
        private final Map<Object, String> fieldErrors = new LinkedHashMap<>();
        private final Map<Object, Object[]> fieldParameters = new LinkedHashMap<>();
        private String summaryMessage;

        public Builder summary(String summaryMessage) {
            this.summaryMessage = summaryMessage;
            return this;
        }

        public Builder fieldError(Object fieldKey, String message) {
            if (fieldKey != null && message != null) {
                this.fieldErrors.put(fieldKey, message);
                this.fieldParameters.remove(fieldKey);
            }
            return this;
        }

        /** Like {@link #fieldError}, with a text that is translated once a view shows it. */
        public Builder fieldErrorKey(Object fieldKey, String i18nKey, Object... parameters) {
            fieldErrors.put(fieldKey, i18nKey);
            fieldParameters.put(fieldKey, parameters);
            return this;
        }

        public boolean hasErrors() {
            return !fieldErrors.isEmpty();
        }

        public HookValidationException build() {
            String message = summaryMessage != null
                    ? summaryMessage
                    : String.join("; ", fieldErrors.values());
            return new HookValidationException(message, fieldErrors, null, fieldParameters, summaryMessage == null);
        }
    }
}
