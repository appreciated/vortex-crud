package com.github.appreciated.vortex_crud.core.config.model.fields;

import com.github.appreciated.vortex_crud.core.annotation.NoCoverage;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.VortexCrudFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.customfield.CustomField;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class ColorField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    private List<Validator<?>> validators;
    private boolean required;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    @Builder.Default
    private VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> factory = new Factory<>();

    public static class Factory<ModelClass, FieldType, RepositoryType> implements VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> {
        @Override
        public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
            return new ColorPickerField();
        }

        @NoCoverage
        @Override
        public Collection<Class<?>> getExpectedJavaTypes() {
            return List.of(String.class);
        }
    }

    public static class ColorPickerField extends CustomField<String> {
        private static final Pattern HEX = Pattern.compile("^#[0-9A-Fa-f]{6}$");
        private final Input swatch = new Input();
        private final TextField hex = new TextField();

        public ColorPickerField() {
            swatch.setType("color");
            swatch.getStyle().set("width", "38px").set("height", "36px").set("padding", "2px").set("border", "none").set("background", "transparent");
            hex.setPlaceholder("#000000");
            hex.setWidthFull();
            swatch.addValueChangeListener(e -> {
                if (e.isFromClient() && e.getValue() != null) {
                    hex.setValue(e.getValue());
                    updateValue();
                }
            });
            hex.addValueChangeListener(e -> {
                if (e.isFromClient()) {
                    if (e.getValue() != null && HEX.matcher(e.getValue().trim()).matches()) {
                        swatch.setValue(e.getValue().trim());
                    }
                    updateValue();
                }
            });
            HorizontalLayout row = new HorizontalLayout(swatch, hex);
            row.setAlignItems(FlexComponent.Alignment.CENTER);
            row.setWidthFull();
            add(row);
        }

        @Override
        protected String generateModelValue() {
            String v = hex.getValue();
            return v == null || v.isBlank() ? null : v.trim();
        }

        @Override
        protected void setPresentationValue(String newValue) {
            hex.setValue(newValue != null ? newValue : "");
            if (newValue != null && HEX.matcher(newValue.trim()).matches()) {
                swatch.setValue(newValue.trim());
            }
        }
    }
}
