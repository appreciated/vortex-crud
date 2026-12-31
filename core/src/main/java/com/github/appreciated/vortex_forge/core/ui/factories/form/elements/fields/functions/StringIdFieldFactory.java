package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.textfield.TextField;


/**
 * Factory for string-based ID fields (UUID, etc.).
 * Creates a read-only TextField for displaying string ID values.
 */
public class StringIdFieldFactory<ModelClass, FieldType, RepositoryType> extends TextFieldFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexContext<ModelClass, FieldType, RepositoryType> context) {
        TextField textField = new TextField();
        textField.setReadOnly(true);
        return textField;
    }
}
