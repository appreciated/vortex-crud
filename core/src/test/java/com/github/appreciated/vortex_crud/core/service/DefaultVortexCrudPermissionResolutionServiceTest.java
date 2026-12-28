package com.github.appreciated.vortex_crud.core.service;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultVortexCrudPermissionResolutionServiceTest {

    @Test
    void pathOutsideTheConfiguredRoutesIsNotAnError() {
        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("projects", mock(RouteRenderer.class));
        Application<Object, String, String> application = mock();
        when(application.routes()).thenReturn(routes);
        VortexCrudConfigService<Object, String, String> configService = mock();
        when(configService.configuration()).thenReturn(application);

        var service = new DefaultVortexCrudPermissionResolutionService<>(configService, mock());

        assertNull(service.resolveRouteForPath("my-own-view/1"));
    }
}
