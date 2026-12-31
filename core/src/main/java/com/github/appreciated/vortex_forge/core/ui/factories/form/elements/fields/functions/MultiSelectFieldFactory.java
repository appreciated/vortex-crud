package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.component.EntityMultiSelectComboBoxWrapper;
import com.vaadin.flow.component.Component;


public class MultiSelectFieldFactory<ModelClass, FieldType, RepositoryType> implements VortexFieldFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexContext<ModelClass, FieldType, RepositoryType> context) {
        VortexDataStoreFieldNameResolver<FieldType> resolver = context.fieldNameResolver();
        ReflectionService<FieldType> reflectionService = context.reflectionService();
        return new EntityMultiSelectComboBoxWrapper<>(resolver, dataStoreField, reflectionService);
    }
}
