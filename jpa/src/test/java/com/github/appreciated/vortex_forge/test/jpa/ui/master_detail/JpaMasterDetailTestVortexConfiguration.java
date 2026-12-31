package com.github.appreciated.vortex_forge.test.jpa.ui.master_detail;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_forge.jpa.service.datastore.JpaFieldService;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaApplication;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaDataStoreConfig;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaFormElement;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaFormRoute;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaMasterDetailRoute;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.vaadin.flow.component.icon.VaadinIcon.CHECK_CIRCLE;

@Service
public class JpaMasterDetailTestVortexConfiguration implements VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final JpaMasterDetailTestRepository taskRepository;
    private final JpaFieldService fieldService;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;

    public JpaMasterDetailTestVortexConfiguration(JpaMasterDetailTestRepository taskRepository, JpaFieldService fieldService, JpaFieldAnnotationRegistryService annotationRegistryService) {
        this.taskRepository = taskRepository;
        this.fieldService = fieldService;
        this.annotationRegistryService = annotationRegistryService;
    }

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        var taskStore = new JpaRepositoryDataStore<>(taskRepository, annotationRegistryService);
        Map<Class<?>, VortexDataStore> storeMap = Map.of(taskStore.getModelClass(), taskStore);

        var taskConfig = JpaDataStoreConfig.builder(taskRepository, taskStore)
                .withServices(fieldService, storeMap)
                .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> taskForm = JpaFormRoute.builder()
                .titleField("title")
                .fields(List.of(
                        JpaFormElement.builder("title", "route.tasks.labels.title").build(),
                        JpaFormElement.builder("description", "route.tasks.labels.description").build()
                ))
                .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("tasks", JpaMasterDetailRoute.builder()
                .iconFactory(CHECK_CIRCLE::create)
                .dataStoreConfig(taskConfig)
                .title("route.done-tasks.title")
                .titleField("title")
                .descriptionField("status")
                .form(taskForm)
                .build());

        return JpaApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .build();
    }
}
