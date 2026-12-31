package com.github.appreciated.vortex_forge.core.ui.factories.route.grid;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.RouteRendererSingleChild;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class GridRouteFactory<ModelClass, FieldType, RepositoryType> implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
             VortexPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting) {

        RouteRendererSingleChild<?, ?, ?> routeRenderer =
                (RouteRendererSingleChild<?, ?, ?>) routeResolver.getRouteForIndex(currentPathIndex);

        return new Grid<>(routeResolver,
                routeRenderer,
                context
        );
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }

}
