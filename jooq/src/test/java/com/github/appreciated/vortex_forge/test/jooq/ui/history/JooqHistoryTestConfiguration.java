package com.github.appreciated.vortex_forge.test.jooq.ui.history;

import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.HistoryItemsRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.*;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_forge.jooq.models.Tables.HISTORY_ITEMS;
import static com.github.appreciated.vortex_forge.jooq.models.Tables.HISTORY_LOG;

@Service
public class JooqHistoryTestConfiguration implements VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    final JooqDataStore<HistoryItemsRecord> items;
    final RecordHistory<HistoryItemsRecord> history;
    String apiKey;

    public JooqHistoryTestConfiguration(DSLContext dsl, ReflectionService<TableField<?, ?>> reflectionService) {
        var log = JooqDataStoreConfig.of(HISTORY_LOG)
                .dataStoreInstance(new JooqDataStore<>(HISTORY_LOG.getRecordType(), dsl))
                .fields(Map.of(HISTORY_LOG.CHANGED_BY, JooqTextField.builder().build()))
                .build();
        history = AuditLog.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(log)
                .tableField(HISTORY_LOG.TABLE_NAME)
                .recordField(HISTORY_LOG.RECORD_ID)
                .typeField(HISTORY_LOG.TYPE)
                .changesField(HISTORY_LOG.CHANGES)
                .timeField(HISTORY_LOG.CHANGED_AT)
                .userField(HISTORY_LOG.CHANGED_BY)
                .user(() -> "Tester")
                .apiKeyField(HISTORY_LOG.API_KEY)
                .apiKey(() -> apiKey)
                .reflectionService(reflectionService)
                .build().<HistoryItemsRecord>of("items").withoutValuesOf("secret");
        items = new JooqDataStore<>(HISTORY_ITEMS.getRecordType(), dsl,
                DataStoreHooks.<HistoryItemsRecord>builder().afterChange(history).build()).withTrash(HISTORY_ITEMS.DELETED_AT);
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        var config = JooqDataStoreConfig.of(HISTORY_ITEMS)
                .dataStoreInstance(items)
                .fields(Map.of(
                        HISTORY_ITEMS.ID, JooqNumericIdField.builder().build(),
                        HISTORY_ITEMS.TITLE, JooqTextField.builder().build(),
                        HISTORY_ITEMS.STATUS, JooqSelectField.builder().values("status").build(),
                        HISTORY_ITEMS.DUE, JooqDateField.builder().build(),
                        HISTORY_ITEMS.PARENT_ID, JooqReferenceField.builder().dataStore(items).field(HISTORY_ITEMS.PARENT_ID).searchField(HISTORY_ITEMS.TITLE).children(List.of(HISTORY_ITEMS.TITLE)).orderField(HISTORY_ITEMS.TITLE).searchFields(List.of(HISTORY_ITEMS.STATUS)).minSearchLength(3).build(),
                        HISTORY_ITEMS.SECRET, JooqPasswordField.builder().build()))
                .build();
        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("items", JooqListRoute.builder()
                .dataStoreConfig(config)
                .title("history-test.items")
                .columns(List.of(JooqFormElement.of(HISTORY_ITEMS.TITLE, "history-test.title").build()))
                .form(JooqFormRoute.builder()
                        .titleField(HISTORY_ITEMS.TITLE)
                        .fields(List.of(
                                JooqFormElement.of(HISTORY_ITEMS.TITLE, "history-test.title").build(),
                                JooqFormElement.of(HISTORY_ITEMS.STATUS, "history-test.status").build(),
                                JooqFormElement.of(HISTORY_ITEMS.DUE, "history-test.due").build(),
                                JooqFormElement.of(HISTORY_ITEMS.PARENT_ID, "history-test.parent").build(),
                                JooqFormElement.of(HISTORY_ITEMS.SECRET, "history-test.secret").build()))
                        .build())
                .build());
        routes.put("trash", JooqListRoute.builder()
                .dataStoreConfig(config.trash())
                .title("history-test.trash")
                .columns(List.of(JooqFormElement.of(HISTORY_ITEMS.TITLE, "history-test.title").build()))
                .build());
        return JooqApplication.builder()
                .applicationName("application.name.history-test")
                .i18nBundlePrefix("ui_test_i18n")
                .selects(Selects.builder().configs(Map.of("status", new LinkedHashMap<>(Map.of("open", "history-test.open", "done", "history-test.done")))).build())
                .routes(routes)
                .build();
    }
}
