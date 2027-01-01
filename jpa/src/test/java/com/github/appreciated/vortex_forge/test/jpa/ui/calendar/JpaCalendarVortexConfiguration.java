package com.github.appreciated.vortex_forge.test.jpa.ui.calendar;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_forge.jpa.service.datastore.JpaFieldService;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaApplication;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaCalendarRoute;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaDataStoreConfig;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaFormElement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class JpaCalendarVortexConfiguration implements VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final JpaEventRepository repository;
    private final JpaFieldAnnotationRegistryService annotationRegistryService;
    private final JpaFieldService fieldService;

    public JpaCalendarVortexConfiguration(JpaEventRepository repository,
                                              JpaFieldAnnotationRegistryService annotationRegistryService,
                                              JpaFieldService fieldService) {
        this.repository = repository;
        this.annotationRegistryService = annotationRegistryService;
        this.fieldService = fieldService;
    }

    private final AtomicInteger updateCalls = new AtomicInteger();

    @Bean
    public AtomicInteger updateCalls() {
        return updateCalls;
    }

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        var hooks = DataStoreHooks.<JpaEventEntity>builder()
                .beforeUpdate(entity -> updateCalls.incrementAndGet())
                .build();
        var dataStore = new JpaRepositoryDataStore<>(repository, annotationRegistryService, hooks);
        var config = JpaDataStoreConfig.builder(repository, dataStore)
                        .withServices(fieldService, Map.of(JpaEventEntity.class, dataStore))
                        .build();

        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> eventForm = FormRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder()
                .titleField("title")
                .fields(List.of(
                        JpaFormElement.builder("title", "calendar-test.labels.title").build(),
                        JpaFormElement.builder("startDate", "calendar-test.labels.start").build(),
                        JpaFormElement.builder("endDate", "calendar-test.labels.end").build()
                ))
                .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("calendar", JpaCalendarRoute.builder()
                .dataStoreConfig(config)
                .title("Calendar")
                .titleField("title")
                .startDateField("startDate")
                .endDateField("endDate")
                .searchField("title")
                .form(eventForm)
                .build());

        routes.put("last-year", JpaCalendarRoute.builder()
                .dataStoreConfig(config)
                .title("Calendar")
                .titleField("title")
                .startDateField("startDate")
                .initialDate(() -> LocalDate.now().minusYears(1))
                .build());

        return JpaApplication.builder()
                .applicationName("application.name.calendar-test")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .build();
    }
}
