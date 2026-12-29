package com.github.appreciated.vortex_crud.ui_test_base;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.Map;
import java.util.UUID;

/**
 * Starts an application with a new, empty PostgreSQL database on the configured server, and deletes it in the end.
 */
public class OwnDatabase implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        ConfigurableEnvironment environment = context.getEnvironment();
        String url = environment.getRequiredProperty("spring.datasource.url");
        JdbcTemplate server = new JdbcTemplate(new DriverManagerDataSource(urlOf(url, "postgres"),
                environment.getProperty("spring.datasource.username"), environment.getProperty("spring.datasource.password")));

        String name = "test_" + UUID.randomUUID().toString().replace("-", "");
        server.execute("CREATE DATABASE " + name);
        environment.getPropertySources().addFirst(new MapPropertySource("ownDatabase",
                Map.of("spring.datasource.url", urlOf(url, name))));
        // Many tests run at the same time, and the server has 100 connections
        environment.getPropertySources().addLast(new MapPropertySource("ownDatabaseDefaults",
                Map.of("spring.datasource.hikari.maximum-pool-size", 3)));
        context.addApplicationListener((ApplicationListener<ContextClosedEvent>) event ->
                server.execute("DROP DATABASE IF EXISTS " + name + " WITH (FORCE)"));
    }

    private static String urlOf(String url, String database) {
        return url.replaceFirst("/[^/?]*(\\?.*)?$", "/" + database + "$1");
    }
}
