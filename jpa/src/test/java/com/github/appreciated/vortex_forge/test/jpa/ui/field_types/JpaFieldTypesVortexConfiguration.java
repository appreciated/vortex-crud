package com.github.appreciated.vortex_forge.test.jpa.ui.field_types;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.GlobalRouteAction;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_forge.jpa.service.datastore.JpaFieldService;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaApplication;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaDataStoreConfig;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaFormElement;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaFormRoute;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaListRoute;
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
public class JpaFieldTypesVortexConfiguration implements VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final JpaFieldTypesRepository repository;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;
    private final JpaFieldService fieldService;

    public JpaFieldTypesVortexConfiguration(JpaFieldTypesRepository repository, JpaFieldAnnotationRegistryService annotationRegistryService, JpaFieldService fieldService) {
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
            .fields(List.of(
                JpaFormElement.builder("name", "Name").build(),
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

        return JpaApplication.builder()
            .applicationName("application.name")
            .i18nBundlePrefix("ui_test_i18n")
            .routes(routes)
            .selects(selects)
            .build();
    }
}
