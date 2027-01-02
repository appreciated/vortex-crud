package com.github.appreciated.vortex_forge.core.config;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.ui.routes.PageNotFoundView;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.NotFoundException;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinContext;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.startup.ApplicationRouteRegistry;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.Set;

import static org.mockito.Mockito.*;

class DynamicRouteGeneratorTest {

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void signUpIsOnlyReachableWhenEnabled(boolean signUpEnabled) {
        IdentityAndAccessManagement<Object, String, String> userManagement = mock();
        when(userManagement.isSignUpEnabled()).thenReturn(signUpEnabled);
        doReturn(Div.class).when(userManagement).loginView();
        doReturn(Div.class).when(userManagement).signUpView();
        Application<Object, String, String> application = mock();
        when(application.routes()).thenReturn(new LinkedHashMap<>());
        when(application.identityAndAccessManagement()).thenReturn(userManagement);
        VortexConfigService<Object, String, String> configService = mock();
        when(configService.configuration()).thenReturn(application);
        RouteConfiguration routes = mock();
        ServiceInitEvent event = mock();
        VaadinService service = mock();
        VaadinContext context = mock();
        ApplicationRouteRegistry registry = mock();
        when(event.getSource()).thenReturn(service);
        when(service.getContext()).thenReturn(context);
        when(registry.getErrorNavigationTarget(any(NotFoundException.class))).thenReturn(Optional.empty());
        when(registry.getErrorNavigationTarget(any(com.vaadin.flow.router.AccessDeniedException.class))).thenReturn(Optional.empty());

        try (var routeConfiguration = mockStatic(RouteConfiguration.class);
             var routeRegistry = mockStatic(ApplicationRouteRegistry.class)) {
            routeConfiguration.when(RouteConfiguration::forApplicationScope).thenReturn(routes);
            routeRegistry.when(() -> ApplicationRouteRegistry.getInstance(context)).thenReturn(registry);
            new DynamicRouteGenerator(configService, mock(), mock(), mock()).serviceInit(event);
        }

        verify(registry).setErrorNavigationTargets(Set.of(PageNotFoundView.class, PageNotFoundView.Forbidden.class));
        verify(routes).setRoute("login", Div.class);
        verify(routes, times(signUpEnabled ? 1 : 0)).setRoute("sign-up", Div.class);
    }
}
