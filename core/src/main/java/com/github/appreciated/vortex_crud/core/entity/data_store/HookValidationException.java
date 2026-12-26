package com.github.appreciated.vortex_crud.core.entity.data_store;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exception thrown by {@link com.github.appreciated.vortex_crud.core.config.model.DataStoreHooks}
 * (e.g., {@code beforeCreate} / {@code beforeUpdate}) when domain validation fails.
 * <p>
 * Form routes and dialogs catch this exception, display a user-facing error notification,
 * and mark any referenced field components invalid with their specific error messages.
 */
public class HookValidationException extends RuntimeException {

    private final Map<Object, String> fieldErrors;

    public HookValidationException(String message) {
        super(message);
        this.fieldErrors = Collections.emptyMap();
    }

    public HookValidationException(String message, Map<Object, String> fieldErrors) {
        super(message);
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
                hasValidation.setErrorMessage(errorMessage);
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
        private String summaryMessage;

        public Builder summary(String summaryMessage) {
            this.summaryMessage = summaryMessage;
            return this;
        }

        public Builder fieldError(Object fieldKey, String message) {
            if (fieldKey != null && message != null) {
                this.fieldErrors.put(fieldKey, message);
            }
            return this;
        }

        public boolean hasErrors() {
            return !fieldErrors.isEmpty();
        }

        public HookValidationException build() {
            String message = summaryMessage != null
                    ? summaryMessage
                    : String.join("; ", fieldErrors.values());
            return new HookValidationException(message, fieldErrors);
        }
    }
}
