package com.github.appreciated.vortex_crud.core.config.model.fields;

import com.github.appreciated.vortex_crud.core.annotation.NoCoverage;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.VortexCrudFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.customfield.CustomField;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.Collection;
import java.util.List;

/**
 * Boolean toggle switch field backed by an accessible {@code role="switch"} button styled with
 * Aura/Lumo design tokens. Supports both {@code Boolean}/{@code boolean} and SQLite
 * {@code Integer}/{@code int} columns.
 */
@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class SwitchField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    private List<Validator<?>> validators;
    private boolean required;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    @Builder.Default
    private VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> factory = new Factory<>();

    public static class Factory<ModelClass, FieldType, RepositoryType> implements VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> {
        @Override
        public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
            return new SwitchComponent();
        }

        @NoCoverage
        @Override
        public Collection<Class<?>> getExpectedJavaTypes() {
            return List.of(Boolean.class, boolean.class, Integer.class, int.class);
        }
    }

    public static class SwitchComponent extends CustomField<Boolean> {
        private final NativeButton button = new NativeButton();
        private boolean checked;

        public SwitchComponent() {
            addClassName("vortex-switch-field");
            button.addClassName("vortex-switch");
            button.getElement().setAttribute("type", "button");
            button.getElement().setAttribute("role", "switch");
            button.getElement().setAttribute("aria-checked", "false");

            Span thumb = new Span();
            thumb.addClassName("vortex-switch-thumb");
            button.add(thumb);

            button.addClickListener(e -> {
                if (isReadOnly() || !isEnabled()) {
                    return;
                }
                checked = !checked;
                syncVisualState();
                setModelValue(checked, e.isFromClient());
            });

            add(button);
            setValue(false);
        }

        @Override
        public void setReadOnly(boolean readOnly) {
            super.setReadOnly(readOnly);
            button.getElement().setAttribute("aria-readonly", String.valueOf(readOnly));
            button.setClassName("vortex-switch-readonly", readOnly);
        }

        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            button.setEnabled(enabled);
        }

        @Override
        protected Boolean generateModelValue() {
            return checked;
        }

        @Override
        protected void setPresentationValue(Boolean newPresentationValue) {
            checked = Boolean.TRUE.equals(newPresentationValue);
            syncVisualState();
        }

        private void syncVisualState() {
            button.getElement().setAttribute("aria-checked", String.valueOf(checked));
            button.setClassName("vortex-switch-checked", checked);
        }
    }
}
