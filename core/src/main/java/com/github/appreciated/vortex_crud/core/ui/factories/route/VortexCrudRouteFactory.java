package com.github.appreciated.vortex_crud.core.ui.factories.route;

import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

/**
 * Interface for rendering a route based on the provided configuration and entity management service.
 * Implementations should return a component representing the rendered view for the specified route.
 */

public interface VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> {

    static <T> T requireRoute(RouteRenderer<?, ?, ?> route, Class<T> expectedType, Object factory) {
        if (expectedType.isInstance(route)) {
            return expectedType.cast(route);
        }
        throw new IllegalStateException(factory.getClass().getSimpleName() + " requires a "
                + expectedType.getSimpleName() + " configuration, but received "
                + (route == null ? "null" : route.getClass().getSimpleName()));
    }

    Component renderRoute(
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexCrudPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting
    );

    /**
     * Whether the route implementation is able / required to render route children
     * F.e. The master-detail route is a container route since on the right hand site another route is being rendered
     */
    boolean isContainerRoute();
}
