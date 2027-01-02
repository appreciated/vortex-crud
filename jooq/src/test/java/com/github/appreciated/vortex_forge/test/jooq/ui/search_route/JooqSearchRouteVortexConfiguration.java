package com.github.appreciated.vortex_forge.test.jooq.ui.search_route;

import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.SearchRouteTestRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqApplication;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormElement;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormRoute;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqGridRoute;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqSearchRoute;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqNumericIdField;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqTextField;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_forge.jooq.models.Tables.SEARCH_ROUTE_TEST;

@Configuration
public class JooqSearchRouteVortexConfiguration implements VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public JooqSearchRouteVortexConfiguration(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        // Create DataStore for the search route test entity
        JooqDataStore<SearchRouteTestRecord> store = new JooqDataStore<>(SEARCH_ROUTE_TEST.getRecordType(), dsl);

        @SuppressWarnings("unchecked")
        DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config =
                JooqDataStoreConfig.of(SEARCH_ROUTE_TEST)
                        .dataStoreInstance(store)
                        .fields(Map.of(
                                SEARCH_ROUTE_TEST.ID, JooqNumericIdField.builder().build(),
                                SEARCH_ROUTE_TEST.NAME, JooqTextField.builder().build()
                        ))
                        .build();

        // Create a form route for editing items
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> formRoute = JooqFormRoute.builder()
                .titleField(SEARCH_ROUTE_TEST.NAME)
                .fields(List.of(
                        JooqFormElement.of(SEARCH_ROUTE_TEST.NAME, "search-test.labels.name").build()
                ))
                .build();

        // Create the grid route that will be searchable
        GridRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> gridRoute = JooqGridRoute.builder()
                .dataStoreConfig(config)
                .title("route.search-test.grid.title")
                .titleField(SEARCH_ROUTE_TEST.NAME)
                .searchField(SEARCH_ROUTE_TEST.NAME)
                .form(formRoute)
                .build();

        // A second route on the same table, to verify search doesn't list records twice
        GridRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> duplicateRoute = JooqGridRoute.builder()
                .dataStoreConfig(config)
                .title("route.search-test.grid.title")
                .titleField(SEARCH_ROUTE_TEST.NAME)
                .searchField(SEARCH_ROUTE_TEST.NAME)
                .form(formRoute)
                .build();

        // Create search route with explicit searchable routes
        RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>> searchRoute = JooqSearchRoute.builder()
                .title("route.search-test.search.title")
                .defaultRoute(true)
                .searchableRoutes(List.of(gridRoute, duplicateRoute))
                .build();

        var routes = new java.util.LinkedHashMap<String, RouteRenderer<?, ?, ?>>();
        routes.put("grid", gridRoute);
        routes.put("grid-copy", duplicateRoute);
        routes.put("search", searchRoute);

        return JooqApplication.builder()
                .applicationName("application.name.search-test")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .build();
    }
}
