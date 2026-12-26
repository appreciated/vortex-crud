package com.github.appreciated.vortex_crud.core.ui.factories.route.tree_grid;

import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.TreeGridRoute;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.tree_grid.component.TreeGridView;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class TreeGridRouteFactory<ModelClass, FieldType, RepositoryType>
        implements VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    @SuppressWarnings("unchecked")
    public Component renderRoute(
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexCrudPathToRouteResolver routeResolver,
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
