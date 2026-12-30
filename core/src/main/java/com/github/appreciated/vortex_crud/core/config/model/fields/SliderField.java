package com.github.appreciated.vortex_crud.core.config.model.fields;

import com.github.appreciated.vortex_crud.core.annotation.NoCoverage;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.VortexCrudFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.customfield.CustomField;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.Collection;
import java.util.List;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class SliderField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    private List<Validator<?>> validators;
    private boolean required;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    @Builder.Default
    private double min = 0;
    @Builder.Default
    private double max = 100;
    @Builder.Default
    private double step = 1;
    private String unit;
    @Builder.Default
    private VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> factory = new Factory<>();

    public static class Factory<ModelClass, FieldType, RepositoryType> implements VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> {
        @Override
        public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
            if (dataStoreField instanceof SliderField<?, ?, ?> sf) {
                return new RangeSliderField(sf.min(), sf.max(), sf.step(), sf.unit());
            }
            return new RangeSliderField(0, 100, 1, null);
        }

        @NoCoverage
        @Override
        public Collection<Class<?>> getExpectedJavaTypes() {
            return List.of(Double.class, double.class, Integer.class, int.class);
        }
    }

    public static class RangeSliderField extends CustomField<Double> {
        private final Input range = new Input();
        private final Span readout = new Span();
        private final String unit;

        public RangeSliderField(double min, double max, double step, String unit) {
            this.unit = unit;
            range.setType("range");
            range.getElement().setAttribute("min", String.valueOf(min));
            range.getElement().setAttribute("max", String.valueOf(max));
            range.getElement().setAttribute("step", String.valueOf(step));
            range.getStyle().set("flex", "1");
            readout.getStyle().set("min-width", "3.5rem").set("text-align", "right").set("color", "var(--vaadin-text-color-secondary)");
            range.addValueChangeListener(e -> {
                updateReadout(parse(e.getValue()));
                if (e.isFromClient()) {
                    updateValue();
                }
            });
            HorizontalLayout row = new HorizontalLayout(range, readout);
            row.setAlignItems(FlexComponent.Alignment.CENTER);
            row.setWidthFull();
            add(row);
        }

        private Double parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            try {
                return Double.parseDouble(raw.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }

        private void updateReadout(Double value) {
            if (value == null) {
                readout.setText("");
                return;
            }
            String formatted = (value == Math.rint(value)) ? String.valueOf(value.longValue()) : String.valueOf(value);
            readout.setText(unit != null && !unit.isBlank() ? formatted + " " + unit : formatted);
        }

        @Override
        protected Double generateModelValue() {
            return parse(range.getValue());
        }

        @Override
        protected void setPresentationValue(Double newValue) {
            range.setValue(newValue != null ? String.valueOf(newValue) : "");
            updateReadout(newValue);
        }
    }
}
