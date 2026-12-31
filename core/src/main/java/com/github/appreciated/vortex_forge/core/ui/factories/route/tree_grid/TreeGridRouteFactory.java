package com.github.appreciated.vortex_forge.core.ui.factories.route.tree_grid;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.TreeGridRoute;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.tree_grid.component.TreeGridView;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class TreeGridRouteFactory<ModelClass, FieldType, RepositoryType>
        implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    @SuppressWarnings("unchecked")
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting) {

        RouteRenderer<?, ?, ?> routeRenderer = routeResolver.getRouteForIndex(currentPathIndex);
        return new TreeGridView<>(
                (TreeGridRoute<ModelClass, FieldType, RepositoryType>) routeRenderer,
                context,
                routeResolver
        );
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
