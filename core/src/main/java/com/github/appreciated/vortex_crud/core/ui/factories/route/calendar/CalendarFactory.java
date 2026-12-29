package com.github.appreciated.vortex_crud.core.ui.factories.route.calendar;

import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.CalendarRoute;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.calendar.component.CalendarView;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class CalendarFactory<ModelClass, FieldType, RepositoryType> implements VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexCrudPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting) {
        @SuppressWarnings("unchecked")
        CalendarRoute<ModelClass, FieldType, RepositoryType> calendarRoute =
                (CalendarRoute<ModelClass, FieldType, RepositoryType>) VortexCrudRouteFactory.requireRoute(
                        routeResolver.getRouteForIndex(currentPathIndex), CalendarRoute.class, this);

        return new CalendarView<>(calendarRoute, context, routeResolver, detailRouteSetting);
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
