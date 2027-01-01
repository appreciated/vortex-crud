package com.github.appreciated.vortex_forge.core.ui.factories.route.notifications;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.NotificationsRoute;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class NotificationsRouteFactory<ModelClass, FieldType, RepositoryType> implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    @SuppressWarnings("unchecked")
    public Component renderRoute(VortexContext<ModelClass, FieldType, RepositoryType> context, Integer currentPathIndex,
                                 VortexPathToRouteResolver routeResolver, @Nullable DetailRouteSetting detailRouteSetting) {
        var route = (NotificationsRoute<ModelClass, FieldType, RepositoryType>) VortexRouteFactory.requireRoute(
                routeResolver.getRouteForIndex(currentPathIndex), NotificationsRoute.class, this);
        return new NotificationsView<>(context, route);
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
