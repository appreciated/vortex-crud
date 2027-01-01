package com.github.appreciated.vortex_forge.test.jpa.ui.history;

import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_forge.jpa.service.datastore.JpaFieldService;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class JpaHistoryTestConfiguration implements VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    final JpaRepositoryDataStore<JpaHistoryItem> items;
    final RecordHistory<JpaHistoryItem> history;
    String apiKey;
    private final JpaHistoryItemRepository repository;
    private final JpaFieldService fieldService;

    public JpaHistoryTestConfiguration(JpaHistoryItemRepository repository, JpaHistoryLogRepository logRepository,
                                       JpaFieldAnnotationRegistryService annotations, JpaFieldService fieldService,
                                       ReflectionService<String> reflectionService) {
        this.repository = repository;
        this.fieldService = fieldService;
        var log = JpaDataStoreConfig.builder(logRepository, new JpaRepositoryDataStore<>(logRepository, annotations))
                .withServices(fieldService, Map.of()).build();
        history = AuditLog.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder()
                .dataStoreConfig(log)
                .tableField("tableName")
                .recordField("recordId")
                .typeField("type")
                .changesField("changes")
                .timeField("changedAt")
                .userField("changedBy")
                .user(() -> "Tester")
                .apiKeyField("apiKey")
                .apiKey(() -> apiKey)
                .reflectionService(reflectionService)
                .build().<JpaHistoryItem>of("items").withoutValuesOf("secret");
        items = new JpaRepositoryDataStore<>(repository, annotations,
                DataStoreHooks.<JpaHistoryItem>builder().afterChange(history).build()).withTrash("deletedAt");
    }

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        var config = JpaDataStoreConfig.builder(repository, items).withServices(fieldService, Map.of(JpaHistoryItem.class, items)).build();
        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("items", JpaListRoute.builder()
                .dataStoreConfig(config)
                .title("history-test.items")
                .columns(List.of(JpaFormElement.builder("title", "history-test.title").build()))
                .form(JpaFormRoute.builder()
                        .titleField("title")
                        .fields(List.of(
                                JpaFormElement.builder("title", "history-test.title").build(),
                                JpaFormElement.builder("status", "history-test.status").build(),
                                JpaFormElement.builder("due", "history-test.due").build(),
                                JpaFormElement.builder("parent", "history-test.parent").build(),
                                JpaFormElement.builder("secret", "history-test.secret").build()))
                        .build())
                .build());
        routes.put("trash", JpaListRoute.builder()
                .dataStoreConfig(config.trash())
                .title("history-test.trash")
                .columns(List.of(JpaFormElement.builder("title", "history-test.title").build()))
                .build());
        return JpaApplication.builder()
                .applicationName("application.name.history-test")
                .i18nBundlePrefix("ui_test_i18n")
                .selects(Selects.builder().configs(Map.of("status", new LinkedHashMap<>(Map.of("open", "history-test.open", "done", "history-test.done")))).build())
                .routes(routes)
                .build();
    }
}
