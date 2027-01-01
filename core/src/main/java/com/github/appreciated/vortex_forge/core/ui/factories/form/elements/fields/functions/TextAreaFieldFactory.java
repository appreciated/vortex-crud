package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions;

import com.github.appreciated.vortex_forge.core.annotation.NoCoverage;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.textfield.TextArea;

import java.util.Collection;
import java.util.List;

public class TextAreaFieldFactory<ModelClass, FieldType, RepositoryType> implements VortexFieldFactory<ModelClass, FieldType, RepositoryType> {

    /** Longer texts scroll, so that they don't push the other inputs out of sight. */
    private static final int MAX_ROWS = 10;

    @Override
    public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexContext<ModelClass, FieldType, RepositoryType> context) {
        TextArea textArea = new TextArea();
        textArea.setWidthFull();
        textArea.setMaxRows(MAX_ROWS);
        return textArea;
    }

    @NoCoverage
    @Override
    public Collection<Class<?>> getExpectedJavaTypes() {
        return List.of(String.class);
    }
}
