package com.github.appreciated.vortex_crud.test.jooq.ui.global_route_action;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.FormValidator;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.Selects;
import com.github.appreciated.vortex_crud.core.config.model.SettingsRoute;
import com.github.appreciated.vortex_crud.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_crud.core.config.model.fields.PdfField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextAreaField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.file_provider.LocalPdfResourceProvider;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.GlobalRouteAction;
import com.github.appreciated.vortex_crud.core.ui.actions.MultiEntityRouteAction;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
import com.vaadin.flow.component.button.Button;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_crud.jooq.models.Tables.GLOBAL_ROUTE_ACTION_TEST;
import static com.vaadin.flow.component.icon.VaadinIcon.COG;
import static com.vaadin.flow.component.icon.VaadinIcon.PRINT;

@Service
public class JooqGlobalRouteActionVortexCrudConfiguration
        implements VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public JooqGlobalRouteActionVortexCrudConfiguration(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        // Selects config
        LinkedHashMap<String, String> tagOptions = new LinkedHashMap<>();
        tagOptions.put("tag1", "Tag 1");
        tagOptions.put("tag2", "Tag 2");

        Map<String, LinkedHashMap<?, String>> selectsConfig = new HashMap<>();
        selectsConfig.put("tags", tagOptions);

        Selects selects = Selects.builder()
            .configs(selectsConfig)
            .build();

        JooqDataStore store = new JooqDataStore(GLOBAL_ROUTE_ACTION_TEST.getRecordType(), dsl);
        var config = JooqDataStoreConfig.of(GLOBAL_ROUTE_ACTION_TEST)
                .dataStoreInstance(store)
                .fields(Map.of(
                        GLOBAL_ROUTE_ACTION_TEST.ID, NumericIdField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                        GLOBAL_ROUTE_ACTION_TEST.NAME, TextField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                        GLOBAL_ROUTE_ACTION_TEST.PDF_DOC, PdfField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                                .resourceProvider(new LocalPdfResourceProvider())
                                .build(),
                        GLOBAL_ROUTE_ACTION_TEST.NOTES, TextAreaField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build()
                ))
                .build();

        // Form Route
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> form = JooqFormRoute.builder()
            .titleField(GLOBAL_ROUTE_ACTION_TEST.NAME)
            .helpText("form.test.help-banner")
            .formValidators(List.of(
                FormValidator.requiredWhen(GLOBAL_ROUTE_ACTION_TEST.NAME, "Strict", GLOBAL_ROUTE_ACTION_TEST.NOTES, "form.test.notes-required-for-strict")
            ))
            .fields(List.of(
                JooqFormElement.of(GLOBAL_ROUTE_ACTION_TEST.NAME, "Name").helperText("form.test.name-helper").build(),
                JooqFormElement.of(GLOBAL_ROUTE_ACTION_TEST.PDF_DOC, "PDF").build(),
                JooqFormElement.of(GLOBAL_ROUTE_ACTION_TEST.NOTES, "Notes").build()
            ))
            .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();

        // List Route with Global Action
        routes.put("missing-features-test", JooqListRoute.builder()
            .dataStoreConfig(config)
            .iconFactory(COG::create)
            .title("route.missing.list")
            .searchField(GLOBAL_ROUTE_ACTION_TEST.NAME)
            .columns(List.of(
                  JooqFormElement.of(GLOBAL_ROUTE_ACTION_TEST.NAME, "Name").build()
            ))
            .actions(List.of(
                 GlobalRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                    .componentFactory(() -> new Button("Print", PRINT.create()))
                    .handler(ctx -> {})
                    .build()
            ))
            .form(form)
            .build());

        routes.put("list-power-features", JooqListRoute.builder()
            .dataStoreConfig(config)
            .iconFactory(COG::create)
            .title("route.missing.list")
            .columns(List.of(
                  JooqFormElement.of(GLOBAL_ROUTE_ACTION_TEST.NAME, "Name").build()
            ))
            .inlineEditable(true)
            .exportEnabled(true)
            .importEnabled(true)
            .filterBuilderEnabled(true)
            .showCountBadge(true)
            .actions(List.of(
                 MultiEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                    .componentFactory(() -> new Button("Bulk Tag"))
                    .confirmTitleKey("bulk.test.confirm.title")
                    .confirmMessageKey("bulk.test.confirm.message")
                    .eachEntity((record, ctx) -> {
                        String current = record.get(GLOBAL_ROUTE_ACTION_TEST.NAME);
                        record.set(GLOBAL_ROUTE_ACTION_TEST.NAME, current + " [tagged]");
                        ctx.dataStore().updateRecordById(record);
                    })
                    .build()
            ))
            .form(form)
            .build());

        routes.put("settings-test", JooqSettingsRoute.builder()
            .dataStoreConfig(config)
            .title("settings.test.title")
            .subtitle("settings.test.subtitle")
            .iconFactory(COG::create)
            .instantSave(true)
            .sections(List.of(
                SettingsRoute.SettingsSection.<TableField<?, ?>>builder()
                    .title("settings.test.section.general")
                    .items(List.of(
                        SettingsRoute.SettingsItem.<TableField<?, ?>>builder()
                            .title("settings.test.item.name.title")
                            .summary("settings.test.item.name.summary")
                            .field(GLOBAL_ROUTE_ACTION_TEST.NAME)
                            .build()
                    ))
                    .build()
            ))
            .build());

        return JooqApplication.builder()
            .applicationName("application.name")
            .i18nBundlePrefix("ui_test_i18n")
            .routes(routes)
            .selects(selects)
            .build();
    }
}
