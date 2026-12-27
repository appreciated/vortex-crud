package com.github.appreciated.vortex_crud.security.core.config;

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