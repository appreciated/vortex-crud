package com.github.appreciated.vortex_forge.core.ui.factories.route.kanban;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.KanbanRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.kanban.component.KanbanView;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class KanbanFactory<ModelClass, FieldType, RepositoryType> implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
             VortexPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting) {

        RouteRenderer<?, ?, ?> routeRenderer = routeResolver.getRouteForIndex(currentPathIndex);
        @SuppressWarnings("unchecked")
        KanbanRoute<ModelClass, FieldType, RepositoryType> kanbanRoute =
                (KanbanRoute<ModelClass, FieldType, RepositoryType>) VortexRouteFactory.requireRoute(
                        routeRenderer, KanbanRoute.class, this);

        return new KanbanView<>(
                kanbanRoute.dataStoreConfig().factory(),
                kanbanRoute,
                context,
                routeResolver,
                detailRouteSetting
        );
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
