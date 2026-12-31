package com.github.appreciated.vortex_forge.core.ui.factories.route.calendar;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.CalendarRoute;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.calendar.component.CalendarView;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class CalendarFactory<ModelClass, FieldType, RepositoryType> implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting) {
        @SuppressWarnings("unchecked")
        CalendarRoute<ModelClass, FieldType, RepositoryType> calendarRoute =
                (CalendarRoute<ModelClass, FieldType, RepositoryType>) VortexRouteFactory.requireRoute(
                        routeResolver.getRouteForIndex(currentPathIndex), CalendarRoute.class, this);

        return new CalendarView<>(calendarRoute, context, routeResolver, detailRouteSetting);
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
