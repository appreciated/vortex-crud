package com.github.appreciated.vortex_forge.core.config.model.fields;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceFieldFactory;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * Thin Field type for ReferenceFieldFactory.
 */
@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class ReferenceField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    private List<Validator<?>> validators;
    private boolean required;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    @Builder.Default
    private VortexFieldFactory<ModelClass, FieldType, RepositoryType> factory = new ReferenceFieldFactory<>();

    @lombok.NonNull
    private FieldType field;
    @lombok.NonNull
    private FieldType searchField;
    private List<FieldType> children;
    private VortexDataStore<FieldType, ?> dataStore;
    /** Field of the same form. Only records with its value in the field {@link #matching} are offered. */
    private FieldType dependsOn;
    private FieldType matching;
    /** More fields of the referenced records to find the typed text in, besides {@link #searchField}. */
    private List<FieldType> searchFields;
    /** Field of the referenced records that sorts them. Without it, they are in the order of their IDs. */
    private FieldType orderField;
    /**
     * A shorter text finds nothing, which spares the database searches that match almost everything. Without a text, the
     * first records are still offered. Tell users about it in the helper text of the form element.
     */
    private int minSearchLength;
    /** Replaces the search for a typed text. Can't be combined with {@link #dependsOn}. */
    private ReferenceSearch search;
}
