package com.github.appreciated.vortex_crud.demo.devplatform.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;

import java.util.*;

import static com.vaadin.flow.spring.security.VaadinSecurityConfigurer.vaadin;

/**
 * Opt-in Keycloak OIDC security configuration activated with {@code --spring.profiles.active=keycloak}.
 * <p>
 * Pairs with the rootless Podman Keycloak service in {@code compose.yaml} ({@code vortex-realm.json})
 * and maps Keycloak {@code realm_access.roles} claims to Spring Security {@code ROLE_*} authorities.
 */
@Configuration
@Profile("keycloak")
public class KeycloakOidcSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain keycloakSecurityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/lucide/*.svg").permitAll()
                .requestMatchers("/frontend/**", "/VAADIN/**").permitAll()
        );
        http.with(vaadin(), configurer ->
                configurer.oauth2LoginPage("/oauth2/authorization/keycloak")
        );
        http.oauth2Login(oauth2 -> oauth2
                .userInfoEndpoint(userInfo -> userInfo.oidcUserService(keycloakOidcUserService()))
        );
        return http.build();
    }

    @Bean
    OAuth2UserService<OidcUserRequest, OidcUser> keycloakOidcUserService() {
        OidcUserService delegate = new OidcUserService();
        return userRequest -> {
            OidcUser oidcUser = delegate.loadUser(userRequest);
            Set<GrantedAuthority> mapped = new HashSet<>(oidcUser.getAuthorities());
            mapped.addAll(extractRealmRoles(oidcUser.getClaims()));
            return new DefaultOidcUser(mapped, oidcUser.getIdToken(), oidcUser.getUserInfo(), "preferred_username");
        };
    }

    /**
     * Extracts Keycloak {@code realm_access.roles} into {@code ROLE_<role>} authorities.
     */
    @SuppressWarnings("unchecked")
    public static Collection<GrantedAuthority> extractRealmRoles(Map<String, Object> claims) {
        if (claims == null) {
            return List.of();
        }
        Object realmAccessObj = claims.get("realm_access");
        if (!(realmAccessObj instanceof Map<?, ?> realmAccess)) {
            return List.of();
        }
        Object rolesObj = realmAccess.get("roles");
        if (!(rolesObj instanceof Collection<?> roles)) {
            return List.of();
        }
        List<GrantedAuthority> result = new ArrayList<>();
        for (Object role : roles) {
            if (role != null && !role.toString().isBlank()) {
                result.add(new SimpleGrantedAuthority("ROLE_" + role.toString().trim()));
            }
        }
        return result;
    }
}
