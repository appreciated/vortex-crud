package com.github.appreciated.vortex_forge.core.ui.factories.route.search;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.routes.search.SearchRouteView;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class SearchRouteFactory<ModelClass, FieldType, RepositoryType> implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting
    ) {
        @SuppressWarnings("unchecked")
        RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer = (RouteRenderer<ModelClass, FieldType, RepositoryType>) routeResolver.getCurrentRoute();
        return new SearchRouteView<>(context, routeRenderer);
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}



