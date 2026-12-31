package com.github.appreciated.vortex_forge.core.ui.factories.route.custom;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import jakarta.annotation.Nullable;

/**
 * No-op factory for CustomRoute. Should never be called since @Route handles the view.
 */
public class CustomRouteFactory<ModelClass, FieldType, RepositoryType>
        implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting
    ) {
        Div error = new Div();
        error.setText("CustomRoute misconfigured - check @Route annotation and path match");
        error.getStyle().set("color", "red").set("padding", "2em");
        return error;
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
