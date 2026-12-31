package com.github.appreciated.vortex_forge.test.jooq.ui.i18n;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.fields.ImageField;
import com.github.appreciated.vortex_forge.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.file_provider.LocalImageResourceProvider;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_forge.jooq.models.Tables.I18N_IMAGES;

@Service
public class JooqI18NTestVortexConfiguration
        implements VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public JooqI18NTestVortexConfiguration(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        JooqDataStore store = new JooqDataStore(I18N_IMAGES.getRecordType(), dsl);
        var config = JooqDataStoreConfig.of(I18N_IMAGES)
                        .dataStoreInstance(store)
                        .fields(Map.of(
                                I18N_IMAGES.ID, NumericIdField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                                I18N_IMAGES.TITLE, TextField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                                I18N_IMAGES.URL, ImageField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                                        .resourceProvider(new LocalImageResourceProvider())
                                        .build()
                        ))
                        .build();

        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> imageForm = JooqFormRoute.builder()
                .titleField(I18N_IMAGES.TITLE)
                .fields(List.of(
                        JooqFormElement.of(I18N_IMAGES.TITLE, "route.images.labels.title").build(),
                        JooqFormElement.of(I18N_IMAGES.URL, "route.images.labels.image").build()
                ))
                .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("images-list", JooqListRoute.builder()
                .dataStoreConfig(config)
                .title("route.images-list")
                .searchField(I18N_IMAGES.TITLE)
                .columns(List.of(
                        JooqFormElement.of(I18N_IMAGES.URL, "route.projects.labels.description").build(),
                        JooqFormElement.of(I18N_IMAGES.TITLE, "route.projects.labels.name").build()
                ))
                .form(imageForm)
                .build());

        return JooqApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .build();
    }

}
