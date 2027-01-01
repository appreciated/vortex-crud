package com.github.appreciated.vortex_forge.test.jpa.ui.history;

import com.github.appreciated.vortex_forge.core.config.model.RecordHistory;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractHistoryTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@Sql("history_test.sql")
public class JpaHistoryTest extends AbstractHistoryTest {
    @Autowired
    private JpaHistoryTestConfiguration configuration;
    @Autowired
    private JpaHistoryItemRepository repository;
    @Autowired
    private VortexTransactions transactions;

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
        item.setDue(LocalDate.of(2027, 1, 5));
        item.setSecret("xyz");
        item.setParent(configuration.items.getRecordById(1));
        configuration.items.updateRecordById(item);
        configuration.items.updateRecordById(item);

        var entries = entries(2);
        assertEquals(1, entries.size(), "saving without a change is not a change");
        var changes = RecordHistory.changes(entries.getFirst().getChanges());
        assertEquals(Set.of("due", "secret", "parent"), changes.keySet());
        assertEquals("2027-01-05", changes.get("due").get("to"));
        assertNull(changes.get("due").get("from"));
        assertEquals(1, changes.get("parent").get("to"));
        assertEquals(Map.of(), changes.get("secret"));
        assertFalse(entries.getFirst().getChanges().contains("xyz"));
    }

    @Test
    void recordsChangesOfManagedEntities() {
        transactions.executeWithoutResult(() -> {
            var managed = configuration.items.getRecordById(2);
            managed.setTitle("Orchard");
            configuration.items.updateRecordById(managed);
        });
        assertEquals(Map.of("title", Map.of("from", "Garden", "to", "Orchard")), RecordHistory.changes(entries(2).getFirst().getChanges()));
    }

    @Test
    void conditionalUpdatesAreRecordedOnlyIfTheyMatch() {
        var item = configuration.items.getRecordById(2);
        item.setStatus("done");
        assertFalse(configuration.items.updateRecordByIdIfUnchanged(item, "status", "other"));
        assertEquals(0, entries(2).size());
        assertTrue(configuration.items.updateRecordByIdIfUnchanged(item, "status", "open"));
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
        assertEquals(List.of("RESTORED", "DELETED"), entries(1).stream().map(JpaHistoryLog::getType).toList());
    }

    @Test
    void purgeRemovesOldRecordsOnly() {
        var items = configuration.items;
        items.deleteRecordById(2);
        items.deleteRecordById(3);
        var old = repository.findById(3).orElseThrow();
        old.setDeletedAt(LocalDateTime.now().minusDays(40));
        repository.save(old);
        assertEquals(1, items.trash().purge(LocalDateTime.now().minusDays(30)));
        assertEquals(Set.of(1, 2), repository.findAll().stream().map(JpaHistoryItem::getId).collect(java.util.stream.Collectors.toSet()));
        assertEquals("PURGED", entries(3).getFirst().getType());
    }

    private List<JpaHistoryLog> entries(Object id) {
        return configuration.history.entries(id, 10).stream().map(JpaHistoryLog.class::cast).toList();
    }
}
