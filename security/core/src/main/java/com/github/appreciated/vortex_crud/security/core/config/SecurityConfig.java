package com.github.appreciated.vortex_crud.security.core.config;

import org.springframework.security.config.Customizer;
import jakarta.servlet.DispatcherType;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.core.annotation.Order;
import com.github.appreciated.vortex_crud.security.core.service.PasswordAuthentication;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.security.PasswordHasher;
import com.github.appreciated.vortex_crud.security.core.view.LoginView;
import com.vaadin.flow.spring.security.NavigationAccessControlConfigurer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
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

    /** An application replaces the login by declaring its own bean with this name. */
    @Bean
    @ConditionalOnMissingBean(name = "securityFilterChain")
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        permitPublicResources(http);
        return http.with(vaadin(), configurer -> configurer.loginView(LoginView.class)).build();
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

    /** API clients send their credentials with every request, so no session of the UI can be used or created. */
    @Bean
    @Order(0)
    <ModelClass, FieldType, RepositoryType> SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            VortexCrudConfigService<ModelClass, FieldType, RepositoryType> configService,
            ReflectionService<FieldType> reflectionService,
            PasswordEncoder passwordEncoder) {
        AuthenticationManager authenticationManager = credentials ->
                new PasswordAuthentication<>(configService.configuration().identityAndAccessManagement(), reflectionService, passwordEncoder)
                        .authenticateApiClient(credentials.getName(), String.valueOf(credentials.getCredentials()))
                        .orElseThrow(() -> new BadCredentialsException("Unknown user or wrong password"));
        return http.securityMatcher("/api/rest/**", "/api/graphql/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .authenticationManager(authenticationManager)
                .httpBasic(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(CsrfConfigurer::disable)
                .build();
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
    static NavigationAccessControlConfigurer navigationAccessControlConfigurer(VortexCrudNavigationAccessChecker vortexCrudNavigationAccessChecker) {
        return new NavigationAccessControlConfigurer()
                .withNavigationAccessChecker(vortexCrudNavigationAccessChecker);
    }

}