package com.github.appreciated.vortex_forge.core.ui.factories.route.story_map;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.StoryMapRoute;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.story_map.component.StoryMapView;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class StoryMapFactory<ModelClass, FieldType, RepositoryType>
        implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    @SuppressWarnings("unchecked")
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexPathToRouteResolver routeResolver,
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
