package com.github.appreciated.vortex_forge.core.config.model.fields;

import com.github.appreciated.vortex_forge.core.annotation.NoCoverage;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.time.Duration;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class TimeField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    private List<Validator<?>> validators;
    private boolean required;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    private Duration step;
    @Builder.Default
    private VortexFieldFactory<ModelClass, FieldType, RepositoryType> factory = new Factory<>();

    public static class Factory<ModelClass, FieldType, RepositoryType> implements VortexFieldFactory<ModelClass, FieldType, RepositoryType> {
        @Override
        public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexContext<ModelClass, FieldType, RepositoryType> context) {
            TimePicker picker = new TimePicker();
            if (dataStoreField instanceof TimeField<?, ?, ?> tf && tf.step() != null) {
                picker.setStep(tf.step());
            }
            return picker;
        }

        @NoCoverage
        @Override
        public Collection<Class<?>> getExpectedJavaTypes() {
            return List.of(LocalTime.class);
        }
    }
}
