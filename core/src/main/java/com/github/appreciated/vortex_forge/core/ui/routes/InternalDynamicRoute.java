package com.github.appreciated.vortex_forge.core.ui.routes;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexDefaultRouteRedirectConfiguration;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.service.VortexContextProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;

import java.util.Objects;

/**
 * A dynamic route component that renders different views based on the route path.
 * It uses the {@link VortexContext} to retrieve configuration details and the factory instance
 * to generate the appropriate view container for the specified route.
 * Implements {@link BeforeEnterObserver} to handle navigation events and dynamically update the view.
 * <p>
 * This class serves as the entry point for all dynamic routes in the application.
 * </p>
 *
 * @param <ModelClass>     The type of the model class.
 * @param <FieldType>      The type of the field identifier.
 * @param <RepositoryType> The type of the repository.
 */
public class InternalDynamicRoute<ModelClass, FieldType, RepositoryType> extends Div implements BeforeEnterObserver {

    private final VortexContext context;
    private final VortexDefaultRouteRedirectConfiguration<ModelClass, FieldType, RepositoryType> configuration;

    /**
     * Constructs a new {@code InternalDynamicRoute}.
     *
     * @param contextProvider The context provider containing services and configuration.
     */
    public InternalDynamicRoute(VortexContextProvider contextProvider, VortexDefaultRouteRedirectConfiguration<ModelClass, FieldType, RepositoryType> configuration) {
        this.context = contextProvider.getContext();
        this.configuration = configuration;
        setSizeFull();
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        var application = context.configService().configuration();
        if (Objects.equals(event.getLocation().getPath(), "")) {
            String target = configuration.getDefaultRouteEntry().getKey();
            if (target != null) {
                event.forwardTo(application.prefixedPath(target));
                return;
            }
        }

        removeAll();
        VortexPathToRouteResolver pathRoutes = new VortexPathToRouteResolver(
                event.getLocation().getPath(),
                application.routes(),
                context.dataStoreUtil(),
                event.getLocation().getQueryParameters(),
                application.normalizedBasePath()
        );
        RouteRenderer<?, ?, ?> currentRouteRenderer = pathRoutes.getCurrentRoute();
        Integer currentIndex = pathRoutes.determineActiveRouteIndex();
        Component component = currentRouteRenderer.factory()
                .renderRoute(context, currentIndex, pathRoutes, new DetailRouteSetting(false, false, false));
        add(component);
    }
}
