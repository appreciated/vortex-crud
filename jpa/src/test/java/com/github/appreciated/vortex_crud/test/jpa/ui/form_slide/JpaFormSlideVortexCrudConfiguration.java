package com.github.appreciated.vortex_crud.test.jpa.ui.form_slide;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.fields.ImageField;
import com.github.appreciated.vortex_crud.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.file_provider.LocalImageResourceProvider;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormSlideFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.CardFactory;
import com.github.appreciated.vortex_crud.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_crud.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class JpaFormSlideVortexCrudConfiguration implements VortexCrudConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final JpaImageRepository imageRepository;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;

    public JpaFormSlideVortexCrudConfiguration(JpaImageRepository imageRepository, JpaFieldAnnotationRegistryService annotationRegistryService) {
        this.imageRepository = imageRepository;
        this.annotationRegistryService = annotationRegistryService;
    }

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        var imageStore = new JpaRepositoryDataStore<>(imageRepository, annotationRegistryService);
        var imageConfig = JpaDataStoreConfig.builder(imageRepository, imageStore)
                        .fields(Map.of(
                                "id", NumericIdField.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder().build(),
                                "title", TextField.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder().build(),
                                "url", ImageField.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder().resourceProvider(new LocalImageResourceProvider()).build()
                        ))
                        .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> imageForm = JpaFormRoute.builder()
                .dialogFactory(new FormSlideFactory<>())
                .itemFactory(new CardFactory<>())
                .titleField("title")
                .fields(List.of(
                        JpaFormElement.builder("title", "route.images.labels.title").build(),
                        JpaFormElement.builder("url", "route.images.labels.image").build()
                ))
                .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> dockedForm = JpaFormRoute.builder()
                .dialogFactory(FormSlideFactory.docked())
                .itemFactory(new CardFactory<>())
                .titleField("title")
                .fields(List.of(
                        JpaFormElement.builder("title", "route.images.labels.title").build(),
                        JpaFormElement.builder("url", "route.images.labels.image").build()
                ))
                .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> contextColumnForm = JpaFormRoute.builder()
                .itemFactory(new CardFactory<>())
                .titleField("title")
                .fields(List.of(
                        JpaFormElement.builder("title", "route.images.labels.title").build()
                ))
                .contextFields(List.of(
                        JpaFormElement.builder("url", "route.images.labels.image").build()
                ))
                .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("images", JpaGridRoute.builder()
                .dataStoreConfig(imageConfig)
                .title("route.images-cards")
                .titleField("title")
                .imageField("url")
                .resourceProvider(new LocalImageResourceProvider())
                .form(imageForm)
                .build());
        routes.put("images-docked", JpaGridRoute.builder()
                .dataStoreConfig(imageConfig)
                .title("route.images-cards")
                .titleField("title")
                .imageField("url")
                .resourceProvider(new LocalImageResourceProvider())
                .form(dockedForm)
                .build());
        routes.put("images-context", JpaGridRoute.builder()
                .dataStoreConfig(imageConfig)
                .title("route.images-cards")
                .titleField("title")
                .imageField("url")
                .resourceProvider(new LocalImageResourceProvider())
                .form(contextColumnForm)
                .build());

        return JpaApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .build();
    }
}
