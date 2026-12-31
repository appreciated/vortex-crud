package com.github.appreciated.vortex_forge.core.config.model;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Typed accessor view over the Vaadin components generated for a form.
 * <p>
 * Intended for use inside {@link FormLogic} callbacks so application code can look up
 * components, attach listeners, and toggle visibility or read-only state without manual
 * {@code instanceof} checks or raw casts. Type mismatches fail fast with a descriptive
 * {@link IllegalStateException}.
 *
 * @param <FieldType> the field identifier type (for example jOOQ {@code TableField} or JPA field name)
 */
public final class FormFields<FieldType> {

    private final Map<FieldType, Component> components;

    private FormFields(Map<FieldType, Component> components) {
        this.components = components == null ? Map.of() : Collections.unmodifiableMap(components);
    }

    public static <FieldType> FormFields<FieldType> of(Map<FieldType, Component> components) {
        return new FormFields<>(components);
    }

    public Map<FieldType, Component> asMap() {
        return components;
    }

    public Optional<Component> get(FieldType field) {
        return Optional.ofNullable(components.get(field));
    }

    /**
     * Returns the component for {@code field} cast to {@code type}, or {@link Optional#empty()} if the
     * field is not present in the form.
     *
     * @throws IllegalStateException if a component exists for {@code field} but is not an instance of {@code type}
     */
    public <C extends Component> Optional<C> get(FieldType field, Class<C> type) {
        Objects.requireNonNull(type, "type");
        Component component = components.get(field);
        if (component == null) {
            return Optional.empty();
        }
        if (!type.isInstance(component)) {
            throw new IllegalStateException("Expected component of type " + type.getSimpleName()
                    + " for field '" + field + "', but found " + component.getClass().getSimpleName());
        }
        return Optional.of(type.cast(component));
    }

    /**
     * Returns the component for {@code field} cast to {@code type}, failing fast if missing or of another type.
     */
    public <C extends Component> C require(FieldType field, Class<C> type) {
        return get(field, type).orElseThrow(() ->
                new IllegalStateException("Form does not contain a component for field '" + field + "'"));
    }

    /**
     * Returns the {@link HasValue} view of {@code field}, or {@link Optional#empty()} if absent.
     *
     * @throws IllegalStateException if the component is present but does not implement {@link HasValue}
     */
    @SuppressWarnings("unchecked")
    public <V> Optional<HasValue<?, V>> valueField(FieldType field) {
        Component component = components.get(field);
        if (component == null) {
            return Optional.empty();
        }
        if (!(component instanceof HasValue<?, ?> hasValue)) {
            throw new IllegalStateException("Component for field '" + field + "' ("
                    + component.getClass().getSimpleName() + ") does not implement HasValue");
        }
        return Optional.of((HasValue<?, V>) hasValue);
    }

    public <V> HasValue<?, V> requireValueField(FieldType field) {
        return this.<V>valueField(field).orElseThrow(() ->
                new IllegalStateException("Form does not contain a value field for '" + field + "'"));
    }

    /**
     * Registers a change listener on {@code field} if it is present in the form.
     */
    public void onChange(FieldType field, Runnable listener) {
        Objects.requireNonNull(listener, "listener");
        valueField(field).ifPresent(hasValue -> hasValue.addValueChangeListener(event -> listener.run()));
    }

    public void setVisible(FieldType field, boolean visible) {
        get(field).ifPresent(component -> component.setVisible(visible));
    }

    public void setReadOnly(FieldType field, boolean readOnly) {
        valueField(field).ifPresent(hasValue -> hasValue.setReadOnly(readOnly));
    }
}
