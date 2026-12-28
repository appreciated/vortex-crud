package com.github.appreciated.vortex_crud.core.config;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.RouteConfiguration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.LinkedHashMap;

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
        VortexCrudConfigService<Object, String, String> configService = mock();
        when(configService.configuration()).thenReturn(application);
        RouteConfiguration routes = mock();

        try (var routeConfiguration = mockStatic(RouteConfiguration.class)) {
            routeConfiguration.when(RouteConfiguration::forApplicationScope).thenReturn(routes);
            new DynamicRouteGenerator(configService, mock(), mock(), mock()).serviceInit(null);
        }

        verify(routes).setRoute("login", Div.class);
        verify(routes, times(signUpEnabled ? 1 : 0)).setRoute("sign-up", Div.class);
    }
}
