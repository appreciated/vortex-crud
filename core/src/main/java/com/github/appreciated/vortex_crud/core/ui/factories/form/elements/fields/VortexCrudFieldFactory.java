package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields;

import com.github.appreciated.vortex_crud.core.annotation.NoCoverage;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.Component;

import java.util.Collection;
import java.util.List;

public interface VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> {
    Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexCrudContext<ModelClass, FieldType, RepositoryType> context);

    @NoCoverage
    Collection<String> getValidDatabaseTypesForExpectedType();

    /**
     * Returns the expected Java types that this field factory can handle.
     * Used for runtime validation to ensure model field types match UI field types.
     *
     * @return Collection of Java classes this field factory expects, or empty list if any type is acceptable
     */
    @NoCoverage
    default Collection<Class<?>> getExpectedJavaTypes() {
        return List.of();
    }
}
