package com.github.appreciated.vortex_forge.security.core.config;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import com.github.appreciated.vortex_forge.security.core.service.ApiKeyAuthentication;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.security.PasswordHasher;
import com.github.appreciated.vortex_forge.security.core.view.LoginView;
import com.vaadin.flow.spring.security.NavigationAccessControlConfigurer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.AuthenticationFilter;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;

import static com.vaadin.flow.spring.security.VaadinSecurityConfigurer.vaadin;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** An application replaces the login by declaring its own bean with this name. */
    @Bean
    @ConditionalOnMissingBean(name = "securityFilterChain")
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        permitPublicResources(http);
        return http.with(vaadin(), configurer -> configurer
                .loginView(LoginView.class)
                // Let unknown paths reach Vaadin's 404 view for signed-in users instead of Spring Security's 403
                .anyRequest(AuthorizeHttpRequestsConfigurer.AuthorizedUrl::authenticated)).build();
    }

    /** For every login: icons, frontend files and error pages have to be visible before the sign-in. */
    public static void permitPublicResources(HttpSecurity http) {
        http.authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/lucide/*.svg").permitAll()
                .requestMatchers("/frontend/**").permitAll()
                .requestMatchers("/VAADIN/**").permitAll()
        );
    }

    /** API clients send their key with every request. Passwords and sessions of the UI are not accepted. */
    @Bean
    @Order(0)
    <ModelClass, FieldType, RepositoryType> SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            VortexConfigService<ModelClass, FieldType, RepositoryType> configService,
            ReflectionService<FieldType> reflectionService,
            SecurityContextHolderStrategy securityContext) {
        AuthenticationEntryPoint keyRequired = (request, response, exception) -> {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
        };
        AuthenticationManager keyCheck = sent ->
                new ApiKeyAuthentication<>(configService.configuration().identityAndAccessManagement(), reflectionService)
                        .authenticate(String.valueOf(sent.getCredentials()))
                        .orElseThrow(() -> new BadCredentialsException("Unknown or expired API key"));
        var keyFilter = new AuthenticationFilter(keyCheck, SecurityConfig::sentKey);
        // Vaadin replaces the default, which the filter would otherwise use
        keyFilter.setSecurityContextHolderStrategy(securityContext);
        keyFilter.setSuccessHandler((request, response, authentication) -> {
        });
        keyFilter.setFailureHandler(keyRequired::commence);
        return http.securityMatcher("/api/rest/**", "/api/graphql/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .addFilterBefore(keyFilter, AnonymousAuthenticationFilter.class)
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(keyRequired))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(CsrfConfigurer::disable)
                .build();
    }

    private static Authentication sentKey(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        return header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)
                ? new PreAuthenticatedAuthenticationToken("api-key", header.substring(7).trim()) : null;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    PasswordHasher passwordHasher(PasswordEncoder passwordEncoder) {
        return passwordEncoder::encode;
    }

    @Bean
    static NavigationAccessControlConfigurer navigationAccessControlConfigurer(VortexNavigationAccessChecker vortexNavigationAccessChecker) {
        return new NavigationAccessControlConfigurer()
                .withNavigationAccessChecker(vortexNavigationAccessChecker);
    }

}