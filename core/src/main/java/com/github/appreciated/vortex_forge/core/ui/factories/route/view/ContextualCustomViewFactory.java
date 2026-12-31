package com.github.appreciated.vortex_forge.core.ui.factories.route.view;

import com.vaadin.flow.component.Component;

/**
 * Context-aware factory for {@link com.github.appreciated.vortex_forge.core.config.model.CustomViewFactoryRoute}
 * that receives both the loaded record and a {@link CustomViewSupport} helper for datastore access,
 * permission checks, i18n, transactions, and navigation.
 */
@FunctionalInterface
public interface ContextualCustomViewFactory<ModelClass, FieldType, RepositoryType> {
    Component create(ModelClass record, CustomViewSupport<ModelClass, FieldType, RepositoryType> support);
}
