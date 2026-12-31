package com.github.appreciated.vortex_forge.test.jooq.ui.single_component.single_component_route;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.config.model.fields.MarkDownField;
import com.github.appreciated.vortex_forge.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.github.appreciated.vortex_forge.jooq.models.Tables.SINGLE_FORM_ROUTE_TEST;

@Service
public class JooqSingleComponentRouteVortexConfiguration
        implements VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public JooqSingleComponentRouteVortexConfiguration(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        JooqDataStore store = new JooqDataStore(SINGLE_FORM_ROUTE_TEST.getRecordType(), dsl);
        var config = JooqDataStoreConfig.of(SINGLE_FORM_ROUTE_TEST)
                .dataStoreInstance(store)
                .fields(Map.of(
                        SINGLE_FORM_ROUTE_TEST.ID, NumericIdField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                        SINGLE_FORM_ROUTE_TEST.NAME, TextField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                        SINGLE_FORM_ROUTE_TEST.NOTES, MarkDownField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build()
                ))
                .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();

        // Single Component Route
        routes.put("single-component-test", JooqSingleComponentRoute.builder()
             .dataStoreConfig(config)
             .title("route.single-component.title")
             .entityFilterField(SINGLE_FORM_ROUTE_TEST.ID)
             .entityFilterValueProvider(() -> 1)
             .field(SINGLE_FORM_ROUTE_TEST.NOTES) // This is the single component field
             .build());

        return JooqApplication.builder()
            .applicationName("application.name")
            .i18nBundlePrefix("ui_test_i18n")
            .routes(routes)
            .selects(Selects.builder().configs(new HashMap<>()).build())
            .build();
    }
}
