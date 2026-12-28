package com.github.appreciated.vortex_crud.demo.devplatform.security;

import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.UsersRecord;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;

import java.util.*;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.USERS;
import static com.vaadin.flow.spring.security.VaadinSecurityConfigurer.vaadin;

/**
 * Replaces the login of the framework with Keycloak, activated with {@code --spring.profiles.active=keycloak}.
 * {@code compose.yaml} starts a matching Keycloak.
 */
@Configuration
@Profile("keycloak")
public class KeycloakOidcSecurityConfig {

    private final VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>> configService;

    public KeycloakOidcSecurityConfig(VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>> configService) {
        this.configService = configService;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/lucide/*.svg").permitAll()
                .requestMatchers("/frontend/**", "/VAADIN/**").permitAll()
        );
        http.with(vaadin(), configurer ->
                configurer.oauth2LoginPage("/oauth2/authorization/keycloak", "{baseUrl}")
        );
        http.oauth2Login(oauth2 -> oauth2
                .userInfoEndpoint(userInfo -> userInfo.oidcUserService(this::loadUser))
        );
        return http.build();
    }

    private OidcUser loadUser(OidcUserRequest request) {
        OidcUser user = new OidcUserService().loadUser(request);
        createLocalUserIfMissing(user);
        return new DefaultOidcUser(extractRealmRoles(user.getClaims()), user.getIdToken(), user.getUserInfo(), "preferred_username");
    }

    /** Issues, API keys and other records refer to the local user. */
    private void createLocalUserIfMissing(OidcUser user) {
        var users = configService.configuration().identityAndAccessManagement().dataStoreInstance();
        if (users.getRecordsFromTableWhereColumnEquals(USERS.USERNAME, user.getPreferredUsername(), 0, 1).isEmpty()) {
            UsersRecord record = (UsersRecord) users.newInstance();
            record.setUsername(user.getPreferredUsername());
            record.setFirstName(user.getGivenName());
            record.setLastName(user.getFamilyName());
            users.insertRecord(record);
        }
    }

    /**
     * Extracts Keycloak {@code realm_access.roles} as authorities, which count as roles of the application.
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
                result.add(new SimpleGrantedAuthority(role.toString().trim()));
            }
        }
        return result;
    }
}
