package com.github.appreciated.vortex_forge.core.config;

import com.github.appreciated.vortex_forge.core.ui.routes.PageNotFoundView;
import com.vaadin.flow.router.AccessDeniedException;
import com.vaadin.flow.router.RouteAccessDeniedError;
import java.util.HashSet;
import java.util.Set;
import com.vaadin.flow.router.RouteNotFoundError;
import com.vaadin.flow.router.NotFoundException;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.startup.ApplicationRouteRegistry;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.CustomRoute;
import com.github.appreciated.vortex_forge.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.validation.ConfigurationConsistencyValidator;
import com.github.appreciated.vortex_forge.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_forge.core.service.validation.ConfigurationI18nValidator;
import com.github.appreciated.vortex_forge.core.ui.routes.InternalDynamicRoute;
import com.github.appreciated.vortex_forge.core.ui.routes.ProxyRouterLayout;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

@Component
public class DynamicRouteGenerator implements VaadinServiceInitListener, SmartInitializingSingleton {

    private final VortexConfigService<?, ?, ?> configService;
    private final ConfigurationI18nValidator i18nValidator;
    private final ConfigurationFieldValidator fieldValidator;
    private final ConfigurationConsistencyValidator consistencyValidator;

    public DynamicRouteGenerator(VortexConfigService<?, ?, ?> configService,
                                  ConfigurationI18nValidator i18nValidator,
                                  ConfigurationFieldValidator fieldValidator,
                                  ConfigurationConsistencyValidator consistencyValidator) {
        this.configService = configService;
        this.i18nValidator = i18nValidator;
        this.fieldValidator = fieldValidator;
        this.consistencyValidator = consistencyValidator;
    }

    @Override
    public void afterSingletonsInstantiated() {
        consistencyValidator.validate(configService.configuration());
    }

    @Override
    public void serviceInit(ServiceInitEvent event) {
        Application<?, ?, ?> configuration = configService.configuration();
        i18nValidator.validate(configuration);
        fieldValidator.validate(configuration);
        processConfiguration(configuration, event.getSource());
    }

    private <ModelClass, FieldType, RepositoryType> void processConfiguration(Application<ModelClass, FieldType, RepositoryType> application, VaadinService service) {
        var routes = application.routes();
        RouteConfiguration configuration = RouteConfiguration.forApplicationScope();

        routes.forEach((path, routeRenderer) -> {
            String fullPath = application.prefixedPath(path);
            if (routeRenderer instanceof CustomRoute<?, ?, ?> customRoute) {
                configuration.setRoute(fullPath, customRoute.componentClass(), ProxyRouterLayout.class);
            } else {
                configuration.setRoute(fullPath + "/:path*", InternalDynamicRoute.class, ProxyRouterLayout.class);
            }
        });

        // An application can bring its own pages for these
        var registry = ApplicationRouteRegistry.getInstance(service.getContext());
        Set<Class<? extends com.vaadin.flow.component.Component>> errorTargets = new HashSet<>();
        if (registry.getErrorNavigationTarget(new NotFoundException()).filter(target -> target.getNavigationTarget() != RouteNotFoundError.class).isEmpty()) {
            errorTargets.add(PageNotFoundView.class);
        }
        if (registry.getErrorNavigationTarget(new AccessDeniedException()).filter(target -> target.getNavigationTarget() != RouteAccessDeniedError.class).isEmpty()) {
            errorTargets.add(PageNotFoundView.Forbidden.class);
        }
        if (!errorTargets.isEmpty()) {
            registry.setErrorNavigationTargets(errorTargets);
        }

        IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> userManagement = application.identityAndAccessManagement();
        if (userManagement != null && userManagement.externalLogin() == null) {
            configuration.setRoute("login", userManagement.loginView());
            if (userManagement.isSignUpEnabled()) {
                configuration.setRoute("sign-up", userManagement.signUpView());
            }
        }
    }

}
