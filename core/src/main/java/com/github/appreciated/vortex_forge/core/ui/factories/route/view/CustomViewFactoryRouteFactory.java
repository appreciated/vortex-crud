package com.github.appreciated.vortex_forge.core.ui.factories.route.view;

import com.vaadin.flow.router.NotFoundException;
import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.CustomViewFactoryRoute;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class CustomViewFactoryRouteFactory<ModelClass, FieldType, RepositoryType> implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting
    ) {
        @SuppressWarnings("unchecked")
        CustomViewFactoryRoute<ModelClass, FieldType, RepositoryType> routeRenderer =
                (CustomViewFactoryRoute<ModelClass, FieldType, RepositoryType>) VortexRouteFactory.requireRoute(
                        routeResolver.getRouteForIndex(currentPathIndex), CustomViewFactoryRoute.class, this);

        DataStoreConfig<ModelClass, FieldType, RepositoryType> tables = routeRenderer.dataStoreConfig();
        VortexDataStore<FieldType, ModelClass> dataStore = tables.dataStoreInstance();

        ModelClass entity;
        boolean creationMode = detailRouteSetting != null && detailRouteSetting.isCreationMode();

        if (creationMode) {
            entity = dataStore.newInstance();
        } else {
            // Traditional mode: fetch by ID from URL path
            entity = dataStore.getRecordById(routeResolver.getRecordId());
            if (entity == null) {
                throw new NotFoundException();
            }
        }

        if (routeRenderer.contextualViewFactory() != null) {
            return routeRenderer.contextualViewFactory().create(entity, CustomViewSupport.of(context, routeRenderer));
        }

        @SuppressWarnings("unchecked")
        var factory = (com.github.appreciated.vortex_forge.core.ui.factories.route.view.CustomViewFactory<Object>) routeRenderer.viewFactory();
        return factory.create(entity);
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
