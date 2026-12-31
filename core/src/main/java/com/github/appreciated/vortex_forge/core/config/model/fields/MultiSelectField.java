package com.github.appreciated.vortex_forge.core.config.model.fields;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.MultiSelectFieldFactory;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * Thin Field type for MultiSelectFieldFactory.
 */
@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class MultiSelectField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    private List<Validator<?>> validators;
    private boolean required;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    @Builder.Default
    private VortexFieldFactory<ModelClass, FieldType, RepositoryType> factory = new MultiSelectFieldFactory<>();
    FieldType field;
    FieldType searchField;
    List<FieldType> children;
    VortexDataStore<FieldType, ?> dataStore;
}
