package com.github.appreciated.vortex_forge.core.service;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultVortexPermissionResolutionServiceTest {

    @Test
    void pathOutsideTheConfiguredRoutesIsNotAnError() {
        assertNull(service("", mock(RouteRenderer.class)).resolveRouteForPath("my-own-view/1"));
    }

    @Test
    void routesBelowTheBasePathAreFound() {
        RouteRenderer<?, ?, ?> projects = mock(RouteRenderer.class, RETURNS_DEEP_STUBS);
        var service = service("admin", projects);

        assertSame(projects, service.resolveRouteForPath("admin/projects"));
        assertNull(service.resolveRouteForPath("admin/my-own-view"));
    }

    private static DefaultVortexPermissionResolutionService<Object, String, String> service(String basePath, RouteRenderer<?, ?, ?> projects) {
        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("projects", projects);
        Application<Object, String, String> application = mock();
        when(application.routes()).thenReturn(routes);
        when(application.normalizedBasePath()).thenReturn(basePath);
        VortexConfigService<Object, String, String> configService = mock();
        when(configService.configuration()).thenReturn(application);
        return new DefaultVortexPermissionResolutionService<>(configService, mock());
    }
}
