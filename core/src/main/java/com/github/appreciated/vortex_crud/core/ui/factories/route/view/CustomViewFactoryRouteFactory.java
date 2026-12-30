package com.github.appreciated.vortex_crud.core.ui.factories.route.view;

import com.vaadin.flow.router.NotFoundException;
import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.CustomViewFactoryRoute;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class CustomViewFactoryRouteFactory<ModelClass, FieldType, RepositoryType> implements VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexCrudPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting
    ) {
        @SuppressWarnings("unchecked")
        CustomViewFactoryRoute<ModelClass, FieldType, RepositoryType> routeRenderer =
                (CustomViewFactoryRoute<ModelClass, FieldType, RepositoryType>) VortexCrudRouteFactory.requireRoute(
                        routeResolver.getRouteForIndex(currentPathIndex), CustomViewFactoryRoute.class, this);

        DataStoreConfig<ModelClass, FieldType, RepositoryType> tables = routeRenderer.dataStoreConfig();
        VortexCrudDataStore<FieldType, ModelClass> dataStore = tables.dataStoreInstance();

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
        var factory = (com.github.appreciated.vortex_crud.core.ui.factories.route.view.CustomViewFactory<Object>) routeRenderer.viewFactory();
        return factory.create(entity);
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
