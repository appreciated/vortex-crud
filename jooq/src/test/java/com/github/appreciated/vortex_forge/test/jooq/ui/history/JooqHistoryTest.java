package com.github.appreciated.vortex_forge.test.jooq.ui.history;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.config.model.RecordHistory;
import com.github.appreciated.vortex_forge.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.HistoryItemsRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqApplication;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqListRoute;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqPasswordField;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.HistoryLogRecord;
import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractHistoryTest;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_forge.jooq.models.Tables.HISTORY_ITEMS;
import static org.junit.jupiter.api.Assertions.*;

@Sql("history_test.sql")
public class JooqHistoryTest extends AbstractHistoryTest {
    @Autowired
    private JooqHistoryTestConfiguration configuration;
    @Autowired
    private DSLContext dsl;
    @Autowired
    private ConfigurationFieldValidator fields;

    @Override
    protected void rename(int id, String title, String apiKey) {
        configuration.apiKey = apiKey;
        try {
            var item = configuration.items.getRecordById(id);
            item.setTitle(title);
            configuration.items.updateRecordById(item);
        } finally {
            configuration.apiKey = null;
        }
    }

    @Test
    void recordsOldAndNewValues() {
        var item = configuration.items.getRecordById(2);
        item.setTitle("Garden");
        item.setDue(LocalDate.of(2027, 1, 5));
        item.setSecret("xyz");
        item.setParentId(1);
        configuration.items.updateRecordById(item);
        item.setTitle("Garden");
        configuration.items.updateRecordById(item);

        var entries = entries(2);
        assertEquals(1, entries.size(), "saving without a change is not a change");
        var changes = RecordHistory.changes(entries.getFirst().getChanges());
        assertEquals(java.util.Set.of("due", "secret", "parent_id"), changes.keySet());
        assertEquals("2027-01-05", changes.get("due").get("to"));
        assertNull(changes.get("due").get("from"));
        assertEquals(1, changes.get("parent_id").get("to"));
        assertEquals(Map.of(), changes.get("secret"));
        assertFalse(entries.getFirst().getChanges().contains("xyz"));
    }

    @Test
    void conditionalUpdatesAreRecordedOnlyIfTheyMatch() {
        var item = configuration.items.getRecordById(2);
        item.setStatus("done");
        assertFalse(configuration.items.updateRecordByIdIfUnchanged(item, HISTORY_ITEMS.STATUS, "other"));
        assertEquals(0, entries(2).size());
        assertTrue(configuration.items.updateRecordByIdIfUnchanged(item, HISTORY_ITEMS.STATUS, "open"));
        assertEquals(Map.of("status", Map.of("from", "open", "to", "done")), RecordHistory.changes(entries(2).getFirst().getChanges()));
    }

    @Test
    void trashKeepsDeletedRecords() {
        var items = configuration.items;
        items.deleteRecordById(1);
        assertNull(items.getRecordById(1));
        assertEquals(2, items.count());
        assertEquals(1, items.trash().count());
        assertThrows(UnsupportedOperationException.class, () -> items.trash().insertRecord(items.newInstance()));
        assertThrows(UnsupportedOperationException.class, () -> items.restoreRecordById(1));

        items.trash().restoreRecordById(1);
        assertEquals("House", items.getRecordById(1).getTitle());
        assertEquals(0, items.trash().count());
        items.trash().restoreRecordById(2);
        assertEquals(List.of("RESTORED", "DELETED"), entries(1).stream().map(HistoryLogRecord::getType).toList());
    }

    @Test
    void purgeRemovesOldRecordsOnly() {
        var items = configuration.items;
        items.deleteRecordById(2);
        items.deleteRecordById(3);
        dsl.update(HISTORY_ITEMS).set(HISTORY_ITEMS.DELETED_AT, LocalDateTime.now().minusDays(40)).where(HISTORY_ITEMS.ID.eq(3)).execute();
        assertEquals(1, items.trash().purge(LocalDateTime.now().minusDays(30)));
        assertEquals(List.of(1, 2), dsl.select(HISTORY_ITEMS.ID).from(HISTORY_ITEMS).orderBy(HISTORY_ITEMS.ID).fetch(HISTORY_ITEMS.ID));
        assertEquals("PURGED", entries(3).getFirst().getType());
    }

    @Test
    void passwordsMustBeExcluded() {
        assertEquals(List.of(), fields.validateAndCollectErrors(configuration.get()));
        RecordHistory<HistoryItemsRecord> everything = configuration.history.auditLog().of("items");
        var store = new JooqDataStore<>(HISTORY_ITEMS.getRecordType(), dsl, DataStoreHooks.<HistoryItemsRecord>builder().afterChange(everything).build());
        var config = JooqDataStoreConfig.of(HISTORY_ITEMS).dataStoreInstance(store)
                .fields(Map.of(HISTORY_ITEMS.SECRET, JooqPasswordField.builder().build())).build();
        var application = JooqApplication.builder().applicationName("application.name.history-test").routes(new java.util.LinkedHashMap<>(Map.of(
                "items", JooqListRoute.builder().dataStoreConfig(config).title("history-test.items").columns(List.of()).build()))).build();
        assertTrue(fields.validateAndCollectErrors(application).getFirst().contains("withoutValuesOf"));
    }

    private List<HistoryLogRecord> entries(Object id) {
        return configuration.history.entries(id, 10).stream().map(HistoryLogRecord.class::cast).toList();
    }
}
