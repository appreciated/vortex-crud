package com.github.appreciated.vortex_forge.core.service;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultVortexPermissionResolutionServiceTest {

    @Test
    void pathOutsideTheConfiguredRoutesIsNotAnError() {
        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("projects", mock(RouteRenderer.class));
        Application<Object, String, String> application = mock();
        when(application.routes()).thenReturn(routes);
        VortexConfigService<Object, String, String> configService = mock();
        when(configService.configuration()).thenReturn(application);

        var service = new DefaultVortexPermissionResolutionService<>(configService, mock());

        assertNull(service.resolveRouteForPath("my-own-view/1"));
    }
}
