package com.github.appreciated.vortex_crud.demo.devplatform;

import com.github.appreciated.vortex_crud.demo.devplatform.security.KeycloakOidcSecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeycloakRoleMapperTest {

    @Test
    void extractsKeycloakRealmRolesAsSpringAuthorities() {
        Map<String, Object> claims = Map.of(
                "preferred_username", "admin@vortex.local",
                "realm_access", Map.of("roles", List.of("admin", "developer", "viewer"))
        );

        Set<String> authorities = KeycloakOidcSecurityConfig.extractRealmRoles(claims).stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        assertEquals(Set.of("ROLE_admin", "ROLE_developer", "ROLE_viewer"), authorities);
    }

    @Test
    void handlesMissingRealmAccessGracefully() {
        assertTrue(KeycloakOidcSecurityConfig.extractRealmRoles(Map.of()).isEmpty());
        assertTrue(KeycloakOidcSecurityConfig.extractRealmRoles(null).isEmpty());
    }
}
