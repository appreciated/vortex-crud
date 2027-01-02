package com.github.appreciated.vortex_forge.security.oidc;

import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.security.core.config.SecurityConfig;
import com.github.appreciated.vortex_forge.security.core.config.VortexSecurityAutoConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.web.SecurityFilterChain;

import static com.vaadin.flow.spring.security.VaadinSecurityConfigurer.vaadin;

/** Replaces the login of the framework as soon as a provider is configured. */
@AutoConfiguration(before = VortexSecurityAutoConfiguration.class)
@ConditionalOnProperty("vortex-forge.oidc.registration")
@EnableConfigurationProperties(OidcLoginProperties.class)
public class OidcLoginAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(OidcLoginAutoConfiguration.class);

    @Bean
    <ModelClass, FieldType, RepositoryType> SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            OidcLoginProperties properties,
            VortexConfigService<ModelClass, FieldType, RepositoryType> configService,
            ReflectionService<FieldType> reflectionService) {
        var userManagement = configService.configuration().identityAndAccessManagement();
        if (userManagement == null || userManagement.externalLogin() == null) {
            throw new IllegalStateException("The OpenID Connect login needs user management with an externalLogin(...)");
        }
        SecurityConfig.permitPublicResources(http);
        http.with(vaadin(), login -> login
                .oauth2LoginPage("/oauth2/authorization/" + properties.registration(), "{baseUrl}")
                .anyRequest(AuthorizeHttpRequestsConfigurer.AuthorizedUrl::authenticated));
        http.oauth2Login(login -> login
                .userInfoEndpoint(userInfo -> userInfo.oidcUserService(new LocalOidcUserService<>(userManagement, reflectionService, properties)))
                // The default is a redirect to the login, which signs in again and never ends
                .failureHandler((request, response, exception) -> {
                    log.warn("Sign-in with OpenID Connect rejected", exception);
                    response.sendError(HttpStatus.FORBIDDEN.value(), "Sign-in rejected");
                }));
        return http.build();
    }
}
