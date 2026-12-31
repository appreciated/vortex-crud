package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions;

import com.github.appreciated.vortex_forge.core.annotation.NoCoverage;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.fields.VideoField;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.component.VideoHasValue;
import com.vaadin.flow.component.Component;

import java.util.Collection;
import java.util.List;

public class VideoFieldFactory<ModelClass, FieldType, RepositoryType> implements VortexFieldFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexContext<ModelClass, FieldType, RepositoryType> context) {
        VideoField<ModelClass, FieldType, RepositoryType> videoField = (VideoField<ModelClass, FieldType, RepositoryType>) dataStoreField;
        return new VideoHasValue(videoField.resourceProvider(), context.iconSet());
    }

    @NoCoverage
    @Override
    public Collection<Class<?>> getExpectedJavaTypes() {
        return List.of(String.class);
    }
}
