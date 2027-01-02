package com.github.appreciated.vortex_forge.test.jpa.ui.search_route;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_forge.jpa.service.datastore.JpaFieldService;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaApplication;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaDataStoreConfig;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaFormElement;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaFormRoute;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaGridRoute;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaSearchRoute;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Map;

@Configuration
public class JpaSearchRouteVortexConfiguration implements VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final JpaSearchRouteRepository repository;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;
    private final JpaFieldService fieldService;

    public JpaSearchRouteVortexConfiguration(
            JpaSearchRouteRepository repository,
            JpaFieldAnnotationRegistryService annotationRegistryService,
            JpaFieldService fieldService) {
        this.repository = repository;
        this.annotationRegistryService = annotationRegistryService;
        this.fieldService = fieldService;
    }

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        // Create DataStore and Config for the search route test entity
        var dataStore = new JpaRepositoryDataStore<>(repository, annotationRegistryService);
        var config = JpaDataStoreConfig.builder(repository, dataStore)
                .withServices(fieldService, Map.of(JpaSearchRouteEntity.class, dataStore))
                .build();

        // Create a form route for editing items
        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> formRoute = JpaFormRoute.builder()
                .titleField("name")
                .fields(List.of(
                        JpaFormElement.builder("name", "search-test.labels.name").build()
                ))
                .build();

        // Create the grid route that will be searchable
        RouteRenderer<JpaRepository<?, ?>, String, JpaRepository<?, ?>> gridRoute = JpaGridRoute.builder()
                .dataStoreConfig(config)
                .title("route.search-test.grid.title")
                .titleField("name")
                .searchField("name")
                .form(formRoute)
                .build();

        // A second route on the same table, to verify search doesn't list records twice
        RouteRenderer<JpaRepository<?, ?>, String, JpaRepository<?, ?>> duplicateRoute = JpaGridRoute.builder()
                .dataStoreConfig(config)
                .title("route.search-test.grid.title")
                .titleField("name")
                .searchField("name")
                .form(formRoute)
                .build();

        // Create search route with explicit searchable routes
        RouteRenderer<JpaRepository<?, ?>, String, JpaRepository<?, ?>> searchRoute = JpaSearchRoute.builder()
                .title("route.search-test.search.title")
                .defaultRoute(true)
                .searchableRoutes(List.of(gridRoute, duplicateRoute))
                .build();

        var routes = new java.util.LinkedHashMap<String, RouteRenderer<?, ?, ?>>();
        routes.put("grid", gridRoute);
        routes.put("grid-copy", duplicateRoute);
        routes.put("search", searchRoute);

        return JpaApplication.builder()
                .applicationName("application.name.search-test")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .build();
    }
}
