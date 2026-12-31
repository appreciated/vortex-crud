package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection;

import com.github.appreciated.vortex_forge.core.config.model.Collection;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.Component;

public interface VortexCollectionFactory<ModelClass, FieldType, RepositoryType> {
    Component createCollection(Object foreignKeyValue,
                               RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer,
                               Collection<ModelClass, FieldType, RepositoryType> factoryConfig,
                               VortexContext<ModelClass, FieldType, RepositoryType> context);
}
