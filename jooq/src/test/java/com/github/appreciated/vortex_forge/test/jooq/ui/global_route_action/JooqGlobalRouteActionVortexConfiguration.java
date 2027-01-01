package com.github.appreciated.vortex_forge.test.jooq.ui.global_route_action;

import com.vaadin.flow.component.html.Span;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.FormValidator;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.config.model.SettingsRoute;
import com.github.appreciated.vortex_forge.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_forge.core.config.model.fields.PdfField;
import com.github.appreciated.vortex_forge.core.config.model.fields.DateField;
import com.github.appreciated.vortex_forge.core.config.model.fields.IntegerField;
import com.github.appreciated.vortex_forge.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextAreaField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.file_provider.LocalPdfResourceProvider;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.GlobalRouteAction;
import com.github.appreciated.vortex_forge.core.ui.actions.MultiEntityRouteAction;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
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

import static com.github.appreciated.vortex_forge.jooq.models.Tables.GLOBAL_ROUTE_ACTION_TEST;
import static com.vaadin.flow.component.icon.VaadinIcon.COG;
import static com.vaadin.flow.component.icon.VaadinIcon.PRINT;

@Service
public class JooqGlobalRouteActionVortexConfiguration
        implements VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public JooqGlobalRouteActionVortexConfiguration(DSLContext dsl) {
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

        LinkedHashMap<String, String> statusOptions = new LinkedHashMap<>();
        statusOptions.put("open", "filter.status.open");
        statusOptions.put("done", "filter.status.done");
        for (int step = 1; step <= 8; step++) {
            statusOptions.put("step" + step, "filter.status.step" + step);
        }
        selectsConfig.put("status", statusOptions);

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
                        GLOBAL_ROUTE_ACTION_TEST.NOTES, TextAreaField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                        GLOBAL_ROUTE_ACTION_TEST.STATUS, SelectField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().values("status").build(),
                        GLOBAL_ROUTE_ACTION_TEST.DUE_DATE, DateField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                        GLOBAL_ROUTE_ACTION_TEST.AMOUNT, IntegerField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build()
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
                  JooqFormElement.of(GLOBAL_ROUTE_ACTION_TEST.NAME, "Name").build(),
                  JooqFormElement.of(GLOBAL_ROUTE_ACTION_TEST.STATUS, "filter.status").build(),
                  JooqFormElement.of(GLOBAL_ROUTE_ACTION_TEST.DUE_DATE, "filter.due").build(),
                  JooqFormElement.of(GLOBAL_ROUTE_ACTION_TEST.AMOUNT, "filter.amount").build()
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
                            .build(),
                        SettingsRoute.SettingsItem.<TableField<?, ?>>builder().title("settings.test.page.title").subRoute("about").build()
                    ))
                    .build()
            ))
            .routes(Map.of("about", JooqPageRoute.builder()
                    .title("settings.test.page.title")
                    .section((context, query) -> new Span("Version 1"))
                    .build()))
            .build());

        routes.put("settings-save-test", JooqSettingsRoute.builder()
            .dataStoreConfig(config)
            .title("settings.test.title")
            .instantSave(false)
            .sections(List.of(SettingsRoute.SettingsSection.<TableField<?, ?>>builder()
                    .title("settings.test.section.general")
                    .items(List.of(SettingsRoute.SettingsItem.<TableField<?, ?>>builder().title("settings.test.item.name.title").field(GLOBAL_ROUTE_ACTION_TEST.NAME).build()))
                    .build()))
            .build());

        return JooqApplication.builder()
            .applicationName("application.name")
            .i18nBundlePrefix("ui_test_i18n")
            .routes(routes)
            .selects(selects)
            .build();
    }
}
