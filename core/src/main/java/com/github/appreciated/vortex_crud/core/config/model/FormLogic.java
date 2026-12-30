package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.data.binder.Binder;

import java.util.Map;

/**
 * Stable escape hatch for customizing a generated form after all fields have been created and bound.
 * <p>
 * Use {@link #typed(Typed)} to work with {@link FormFields} for type-safe component lookups,
 * change listeners, and visibility/read-only toggles.
 */
@FunctionalInterface
public interface FormLogic<ModelClass, FieldType, RepositoryType> {
    void init(Binder<Object> binder, Map<FieldType, Component> components, ModelClass entity, VortexCrudContext<ModelClass, FieldType, RepositoryType> context);

    @FunctionalInterface
    interface Typed<ModelClass, FieldType, RepositoryType> {
        void init(Binder<Object> binder, FormFields<FieldType> fields, ModelClass entity, VortexCrudContext<ModelClass, FieldType, RepositoryType> context);
    }

    static <ModelClass, FieldType, RepositoryType> FormLogic<ModelClass, FieldType, RepositoryType> typed(
            Typed<ModelClass, FieldType, RepositoryType> logic) {
        return (binder, components, entity, context) ->
                logic.init(binder, FormFields.of(components), entity, context);
    }
}
