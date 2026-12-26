package com.github.appreciated.vortex_crud.core.ui.factories.route.story_map;

import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.StoryMapRoute;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.story_map.component.StoryMapView;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class StoryMapFactory<ModelClass, FieldType, RepositoryType>
        implements VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    @SuppressWarnings("unchecked")
    public Component renderRoute(
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexCrudPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting) {

        RouteRenderer<?, ?, ?> routeRenderer = routeResolver.getRouteForIndex(currentPathIndex);
        return new StoryMapView<>(
                (StoryMapRoute<ModelClass, FieldType, RepositoryType>) routeRenderer,
                context,
                routeResolver
        );
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
