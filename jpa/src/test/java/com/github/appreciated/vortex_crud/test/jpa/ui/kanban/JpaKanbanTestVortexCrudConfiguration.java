package com.github.appreciated.vortex_crud.test.jpa.ui.kanban;

import com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar.JpaGridRoute;
import com.github.appreciated.vortex_crud.core.config.model.CustomViewFactoryRoute;
import com.vaadin.flow.component.html.Div;
import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.Selects;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_crud.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_crud.jpa.service.datastore.JpaFieldService;
import com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar.JpaApplication;
import com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar.JpaDataStoreConfig;
import com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar.JpaFormElement;
import com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar.JpaFormRoute;
import com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar.JpaKanbanRoute;
import com.vaadin.flow.component.icon.VaadinIcon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class JpaKanbanTestVortexCrudConfiguration implements VortexCrudConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final JpaKanbanTestRepository taskRepository;
    private final JpaFieldService fieldService;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;

    public JpaKanbanTestVortexCrudConfiguration(JpaKanbanTestRepository taskRepository, JpaFieldService fieldService, JpaFieldAnnotationRegistryService annotationRegistryService) {
        this.taskRepository = taskRepository;
        this.fieldService = fieldService;
        this.annotationRegistryService = annotationRegistryService;
    }

    private final AtomicInteger updateCalls = new AtomicInteger();

    @Bean
    public AtomicInteger updateCalls() {
        return updateCalls;
    }

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        var hooks = DataStoreHooks.<JpaKanbanTestEntity>builder()
                .beforeUpdate(entity -> updateCalls.incrementAndGet())
                .build();
        var taskStore = new JpaRepositoryDataStore<>(taskRepository, annotationRegistryService, hooks);
        Map<Class<?>, VortexCrudDataStore> storeMap = Map.of(taskStore.getModelClass(), taskStore);

        var taskConfig = JpaDataStoreConfig.builder(taskRepository, taskStore)
                .withServices(fieldService, storeMap)
                .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> taskForm = JpaFormRoute.builder()
                .titleField("title")
                .fields(List.of(JpaFormElement.builder("title", "route.tasks.labels.title").build()))
                .build();

        LinkedHashMap<String, String> enumOptions = new LinkedHashMap<>();
        enumOptions.put("a", "enums.option1");
        enumOptions.put("b", "enums.option2");
        enumOptions.put("c", "enums.option3");

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("tasks", JpaKanbanRoute.builder()
                .iconFactory(VaadinIcon.TASKS::create)
                .dataStoreConfig(taskConfig)
                .title("route.open-tasks.title")
                .titleField("title")
                .descriptionField("description")
                .columnField("status")
                .rowIndexField("rowIndex")
                .titleField("title")
                .searchField("title")
                .form(taskForm)
                .build()
        );

        routes.put("boards", JpaGridRoute.builder()
                .hiddenInMenu(true)
                .dataStoreConfig(taskConfig)
                .title("route.tasks.title")
                .titleField("title")
                .form(CustomViewFactoryRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder()
                        .dataStoreConfig(taskConfig)
                        .title("route.tasks.title")
                        .scopedSidebar(true)
                        .viewFactory(record -> new Div())
                        .form(taskForm)
                        .routes(Map.of("edit", taskForm, "tasks", JpaKanbanRoute.builder()
                                .parentRouteName("boards")
                                .parentRouteField("id")
                                .dataStoreConfig(taskConfig)
                                .title("route.open-tasks.title")
                                .titleField("title")
                                .columnField("status")
                                .build()))
                        .build())
                .build());

        return JpaApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .selects(Selects.builder().configs(Map.of("enum-options", enumOptions)).build())
                .build();
    }
}
