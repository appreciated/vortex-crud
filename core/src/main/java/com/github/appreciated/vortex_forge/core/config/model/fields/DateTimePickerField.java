package com.github.appreciated.vortex_forge.core.config.model.fields;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.DateTimePickerFactory;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * Thin Field type for DateTimePickerFactory.
 */
@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class DateTimePickerField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    private List<Validator<?>> validators;
    private boolean required;
    /**
     * Whether the value is a moment, such as when a record was created. Forms, lists and the history show it in the time
     * zone of the user's browser. Without it, everybody sees the same time, as needed for an appointment at a place.
     */
    private boolean moment;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    @Builder.Default
    private VortexFieldFactory<ModelClass, FieldType, RepositoryType> factory = new DateTimePickerFactory<>();
}
