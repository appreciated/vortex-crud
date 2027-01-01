package com.github.appreciated.vortex_forge.test.jpa.ui.global_route_action;

import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaPageRoute;
import com.vaadin.flow.component.html.Span;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.FormValidator;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.config.model.SettingsRoute;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.GlobalRouteAction;
import com.github.appreciated.vortex_forge.core.ui.actions.MultiEntityRouteAction;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_forge.jpa.service.datastore.JpaFieldService;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaApplication;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaDataStoreConfig;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaFormElement;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaFormRoute;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaListRoute;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaSettingsRoute;
import com.vaadin.flow.component.button.Button;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.vaadin.flow.component.icon.VaadinIcon.COG;
import static com.vaadin.flow.component.icon.VaadinIcon.PRINT;

@Service
public class JpaGlobalRouteActionVortexConfiguration implements VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final JpaGlobalRouteActionRepository repository;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;
    private final JpaFieldService fieldService;

    public JpaGlobalRouteActionVortexConfiguration(JpaGlobalRouteActionRepository repository, JpaFieldAnnotationRegistryService annotationRegistryService, JpaFieldService fieldService) {
        this.repository = repository;
        this.annotationRegistryService = annotationRegistryService;
        this.fieldService = fieldService;
    }

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        // Selects config with explicit typing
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


        var taskStore = new JpaRepositoryDataStore<>(repository, annotationRegistryService);
        Map<Class<?>, VortexDataStore> storeMap = Map.of(taskStore.getModelClass(), taskStore);

        var taskConfig = JpaDataStoreConfig.builder(repository, taskStore)
                .withServices(fieldService, storeMap)
                .build();

        // Form Route
        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> form = JpaFormRoute.builder()
            .titleField("name")
            .helpText("form.test.help-banner")
            .formValidators(List.of(
                FormValidator.requiredWhen("name", "Strict", "notes", "form.test.notes-required-for-strict")
            ))
            .fields(List.of(
                JpaFormElement.builder("name", "Name").helperText("form.test.name-helper").build(),
                JpaFormElement.builder("tags", "Tags").build(),
                JpaFormElement.builder("pdfDoc", "PDF").build(),
                JpaFormElement.builder("notes", "Notes").build()
            ))
            .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();

        // List Route with Global Action
        routes.put("missing-features-test", JpaListRoute.builder()
            .dataStoreConfig(taskConfig)
            .iconFactory(COG::create)
            .title("route.missing.list")
            .searchField("name")
            .columns(List.of(
                  JpaFormElement.builder("name", "Name").build()
            ))
            .actions(List.of(
                 GlobalRouteAction.<String, JpaRepository<?, ?>>builder()
                    .componentFactory(() -> new Button("Print", PRINT.create()))
                    .handler(ctx -> {})
                    .build()
            ))
            .form(form)
            .build());

        routes.put("list-power-features", JpaListRoute.builder()
            .dataStoreConfig(taskConfig)
            .iconFactory(COG::create)
            .title("route.missing.list")
            .columns(List.of(
                  JpaFormElement.builder("name", "Name").build(),
                  JpaFormElement.builder("status", "filter.status").build(),
                  JpaFormElement.builder("dueDate", "filter.due").build(),
                  JpaFormElement.builder("amount", "filter.amount").build()
            ))
            .inlineEditable(true)
            .exportEnabled(true)
            .importEnabled(true)
            .filterBuilderEnabled(true)
            .showCountBadge(true)
            .actions(List.of(
                 MultiEntityRouteAction.<String, JpaRepository<?, ?>>builder()
                    .componentFactory(() -> new Button("Bulk Tag"))
                    .confirmTitleKey("bulk.test.confirm.title")
                    .confirmMessageKey("bulk.test.confirm.message")
                    .eachEntity((record, ctx) -> {
                        JpaGlobalRouteActionEntity entity = (JpaGlobalRouteActionEntity) (Object) record;
                        entity.setName(entity.getName() + " [tagged]");
                        ctx.dataStore().updateRecordById(record);
                    })
                    .build()
            ))
            .form(form)
            .build());

        routes.put("settings-test", JpaSettingsRoute.builder()
            .dataStoreConfig(taskConfig)
            .title("settings.test.title")
            .subtitle("settings.test.subtitle")
            .iconFactory(COG::create)
            .instantSave(true)
            .sections(List.of(
                SettingsRoute.SettingsSection.<String>builder()
                    .title("settings.test.section.general")
                    .items(List.of(
                        SettingsRoute.SettingsItem.<String>builder()
                            .title("settings.test.item.name.title")
                            .summary("settings.test.item.name.summary")
                            .field("name")
                            .build(),
                        SettingsRoute.SettingsItem.<String>builder().title("settings.test.page.title").subRoute("about").build()
                    ))
                    .build()
            ))
            .routes(Map.of("about", JpaPageRoute.builder()
                    .title("settings.test.page.title")
                    .section((context, query) -> new Span("Version 1"))
                    .build()))
            .build());

        routes.put("settings-save-test", JpaSettingsRoute.builder()
            .dataStoreConfig(taskConfig)
            .title("settings.test.title")
            .instantSave(false)
            .sections(List.of(SettingsRoute.SettingsSection.<String>builder()
                    .title("settings.test.section.general")
                    .items(List.of(SettingsRoute.SettingsItem.<String>builder().title("settings.test.item.name.title").field("name").build()))
                    .build()))
            .build());

        return JpaApplication.builder()
            .applicationName("application.name")
            .i18nBundlePrefix("ui_test_i18n")
            .routes(routes)
            .selects(selects)
            .build();
    }
}
