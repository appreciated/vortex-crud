package com.github.appreciated.vortex_forge.test.jpa.ui.many_to_many;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ChipCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_forge.jpa.service.JpaManyToMany;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_forge.jpa.service.datastore.JpaFieldService;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.vaadin.flow.component.icon.VaadinIcon.FACTORY;

@Service
public class JpaManyToManyVortexConfiguration implements VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final JpaManyToManyEntityRepository itemRepository;
    private final JpaFieldService fieldService;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;

    public JpaManyToManyVortexConfiguration(JpaManyToManyEntityRepository itemRepository, JpaFieldService fieldService, JpaFieldAnnotationRegistryService annotationRegistryService) {
        this.itemRepository = itemRepository;
        this.fieldService = fieldService;
        this.annotationRegistryService = annotationRegistryService;
    }

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        var itemStore = new JpaRepositoryDataStore<>(itemRepository, annotationRegistryService);
        Map<Class<?>, VortexDataStore> storeMap = Map.of(itemStore.getModelClass(), itemStore);

        var itemConfig = JpaDataStoreConfig.builder(itemRepository, itemStore)
                .withServices(fieldService, storeMap)
                .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> itemForm = JpaFormRoute.builder()
                .titleField("name")
                .fields(List.of(
                        JpaFormElement.builder("name", "relations.labels.name").build(),
                        JpaCollectionElement.builder("relations.labels.related")
                                .field("relatedItems")
                                .listFactory(new ListCollectionFactory<>())
                                .manyToMany(new JpaManyToMany<>(itemRepository, "relatedItems"))
                                .dataStoreConfig(itemConfig)
                                .emptyMessage("relations.related.empty")
                                .children(List.of("name"))
                                .titleField("name")
                                .build()
                ))
                .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("many-to-many-test", JpaListRoute.builder()
                .dataStoreConfig(itemConfig)
                .iconFactory(FACTORY::create)
                .title("relations.tests.many-to-many.title")
                .searchField("name")
                .form(itemForm)
                .columns(List.of(JpaFormElement.builder("name", "relations.labels.name").build()))
                .build());

        routes.put("chips", JpaListRoute.builder()
                .dataStoreConfig(itemConfig)
                .title("relations.tests.many-to-many.title")
                .searchField("name")
                .columns(List.of(JpaFormElement.builder("name", "relations.labels.name").build()))
                .form(JpaFormRoute.builder()
                        .titleField("name")
                        .fields(List.of(
                                JpaFormElement.builder("name", "relations.labels.name").build(),
                                JpaCollectionElement.builder("relations.labels.related")
                                        .field("relatedItems")
                                        .listFactory(new ChipCollectionFactory<>("name", null))
                                        .manyToMany(new JpaManyToMany<>(itemRepository, "relatedItems"))
                                        .dataStoreConfig(itemConfig)
                                        .emptyMessage("relations.related.empty")
                                        .children(List.of("name"))
                                        .titleField("name")
                                        .build()))
                        .build())
                .build());

        return JpaApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .build();
    }
}
