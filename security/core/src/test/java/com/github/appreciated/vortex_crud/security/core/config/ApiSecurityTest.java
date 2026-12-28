package com.github.appreciated.vortex_crud.security.core.config;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class ApiSecurityTest {

    @Test
    void anApiNeedsUserManagementAndRoleChecks() {
        assertThrows(IllegalStateException.class, () -> createChain(null, mock(VortexCrudRbacPermissionChecker.class)));
        assertThrows(IllegalStateException.class, () -> createChain(mock(IdentityAndAccessManagement.class), null));
    }

    private void createChain(IdentityAndAccessManagement<Object, String, Object> userManagement,
                             VortexCrudRbacPermissionChecker<?, ?, ?> checker) throws Exception {
        ObjectProvider<ApiEndpoint> endpoints = mock(ObjectProvider.class);
        when(endpoints.stream()).thenReturn(Stream.of(new ApiEndpoint("/api/test")));
        ObjectProvider<VortexCrudRbacPermissionChecker<?, ?, ?>> checkers = mock(ObjectProvider.class);
        when(checkers.getIfAvailable()).thenReturn((VortexCrudRbacPermissionChecker) checker);
        Application<Object, String, Object> application = mock(Application.class);
        when(application.identityAndAccessManagement()).thenReturn(userManagement);
        VortexCrudConfigService<Object, String, Object> configService = mock(VortexCrudConfigService.class);
        when(configService.configuration()).thenReturn(application);

        new SecurityConfig().apiSecurityFilterChain(mock(HttpSecurity.class), endpoints, checkers, configService,
                mock(ReflectionService.class), mock(PasswordEncoder.class));
    }
}
