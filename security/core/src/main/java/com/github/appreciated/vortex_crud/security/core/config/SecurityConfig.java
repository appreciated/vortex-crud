package com.github.appreciated.vortex_crud.security.core.config;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;
import org.springframework.web.util.pattern.PathPattern;
import java.util.List;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.core.annotation.Order;
import org.springframework.beans.factory.ObjectProvider;
import com.github.appreciated.vortex_crud.security.core.service.PasswordAuthentication;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.security.core.view.LoginView;
import com.vaadin.flow.spring.security.NavigationAccessControlConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import static com.vaadin.flow.spring.security.VaadinSecurityConfigurer.vaadin;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/lucide/*.svg").permitAll()
                .requestMatchers("/frontend/**").permitAll()
                .requestMatchers("/VAADIN/**").permitAll()
        );
        return http.with(vaadin(), configurer -> configurer.loginView(LoginView.class)).build();
    }

    /** API clients send their credentials with every request, so no session of the UI can be used or created. */
    @Bean
    @Order(0)
    <ModelClass, FieldType, RepositoryType> SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            ObjectProvider<ApiEndpoint> endpoints,
            ObjectProvider<VortexCrudRbacPermissionChecker<?, ?, ?>> permissionChecker,
            VortexCrudConfigService<ModelClass, FieldType, RepositoryType> configService,
            ReflectionService<FieldType> reflectionService,
            PasswordEncoder passwordEncoder) {
        List<PathPattern> patterns = endpoints.stream()
                .map(endpoint -> PathPatternParser.defaultInstance.parse(endpoint.pathPattern()))
                .toList();
        if (!patterns.isEmpty() && (permissionChecker.getIfAvailable() == null
                || configService.configuration().identityAndAccessManagement() == null)) {
            throw new IllegalStateException("The API modules need user management and role checks. Add a user store such as "
                    + "security:userstore-local and set Application.identityAndAccessManagement()");
        }
        AuthenticationManager authenticationManager = credentials -> {
            var userManagement = configService.configuration().identityAndAccessManagement();
            return new PasswordAuthentication<>(userManagement, reflectionService, passwordEncoder)
                    .authenticate(credentials.getName(), String.valueOf(credentials.getCredentials()))
                    .orElseThrow(() -> new BadCredentialsException("Unknown user or wrong password"));
        };
        // Sending an error would be forwarded to the UI, which answers with its login page
        AuthenticationEntryPoint unauthorized = (request, response, exception) -> {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"API\"");
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
        };
        return http.securityMatcher(request -> patterns.stream().anyMatch(pattern -> pattern.matches(requestedPath(request))))
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .authenticationManager(authenticationManager)
                .httpBasic(basic -> basic.authenticationEntryPoint(unauthorized))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(CsrfConfigurer::disable)
                .build();
    }

    /** Errors are dispatched to another path, but the rules of the original one still apply. */
    private static PathContainer requestedPath(HttpServletRequest request) {
        Object failedUri = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        String uri = failedUri != null ? failedUri.toString() : request.getRequestURI();
        return PathContainer.parsePath(uri.substring(request.getContextPath().length()));
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    static NavigationAccessControlConfigurer navigationAccessControlConfigurer(VortexCrudNavigationAccessChecker vortexCrudNavigationAccessChecker) {
        return new NavigationAccessControlConfigurer()
                .withNavigationAccessChecker(vortexCrudNavigationAccessChecker);
    }

}