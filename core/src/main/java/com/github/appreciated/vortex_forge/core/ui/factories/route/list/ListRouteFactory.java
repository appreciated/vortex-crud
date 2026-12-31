package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class ListRouteFactory<ModelClass, FieldType, RepositoryType> implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
             VortexPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting) {
        return new List<>(
                currentPathIndex,
                routeResolver,
                context
        );
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
