package com.github.appreciated.vortex_forge.test.jooq.unit;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreHook;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.TestTableRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.util.ArrayList;
import java.util.List;

import static com.github.appreciated.vortex_forge.jooq.models.tables.TestTable.TEST_TABLE;
import static org.junit.jupiter.api.Assertions.*;

/** Without a transaction around the test, which would hide whether the datastore opens one. */
@SpringBootTest(classes = JooqDataStoreTest.Config.class)
@TestPropertySource(properties = "spring.datasource.url=jdbc:sqlite:build/hooks-${random.uuid}.db")
class JooqHookTransactionTest {
    @Autowired DSLContext dsl;
    @Autowired VortexTransactions transactions;

    private final DataStoreHook<TestTableRecord> failing = record -> {
        throw new IllegalStateException("hook");
    };
    private JooqDataStore<TestTableRecord> plain;

    @BeforeEach
    void setUp() {
        dsl.execute("CREATE TABLE IF NOT EXISTS test_table (id INTEGER PRIMARY KEY AUTOINCREMENT, name VARCHAR(255) NOT NULL, age INTEGER NOT NULL)");
        dsl.deleteFrom(TEST_TABLE).execute();
        plain = new JooqDataStore<>(TestTableRecord.class, dsl);
    }

    @Test
    void aFailingHookUndoesTheWrite() {
        var record = person("Alice");
        assertThrows(IllegalStateException.class, () -> store(DataStoreHooks.<TestTableRecord>builder().afterCreate(failing)).insertRecord(record));
        assertEquals(0, plain.count());
        // The form keeps the record, and saving it again creates it
        assertNull(record.getId());
        plain.insertRecord(record);
        assertEquals(List.of("Alice"), names());

        record.setName("Bob");
        assertThrows(IllegalStateException.class, () -> store(DataStoreHooks.<TestTableRecord>builder().afterUpdate(failing)).updateRecordById(record));
        assertEquals(List.of("Alice"), names());
        record.setName("Bob");
        assertThrows(IllegalStateException.class,
                () -> store(DataStoreHooks.<TestTableRecord>builder().afterUpdate(failing)).updateRecordByIdIfUnchanged(record, TEST_TABLE.AGE, 30));
        assertEquals(List.of("Alice"), names());

        assertThrows(IllegalStateException.class, () -> store(DataStoreHooks.<TestTableRecord>builder().afterDelete(failing)).deleteRecordById(record.getId()));
        assertEquals(List.of("Alice"), names());
    }

    @Test
    void writesOfHooksAreUndoneWithTheRecord() {
        var hooks = DataStoreHooks.<TestTableRecord>builder().beforeCreate(record -> plain.insertRecord(person("Log"))).afterCreate(failing);
        assertThrows(IllegalStateException.class, () -> store(hooks).insertRecord(person("Alice")));
        assertEquals(List.of(), names());
    }

    @Test
    void sideEffectsWaitForTheCommit() {
        var sent = new ArrayList<String>();
        DataStoreHook<TestTableRecord> mail = record -> transactions.afterCommit(() -> sent.add(record.getName()));
        store(DataStoreHooks.<TestTableRecord>builder().afterCreate(mail)).insertRecord(person("Alice"));
        assertThrows(IllegalStateException.class, () -> store(DataStoreHooks.<TestTableRecord>builder().afterCreate(mail).afterCreate(failing)).insertRecord(person("Bob")));
        assertEquals(List.of("Alice"), sent);
    }

    private JooqDataStore<TestTableRecord> store(DataStoreHooks.DataStoreHooksBuilder<TestTableRecord> hooks) {
        return new JooqDataStore<>(TestTableRecord.class, dsl, hooks.build());
    }

    private TestTableRecord person(String name) {
        var record = plain.newInstance();
        record.setName(name);
        record.setAge(30);
        return record;
    }

    private List<String> names() {
        return dsl.select(TEST_TABLE.NAME).from(TEST_TABLE).fetch(TEST_TABLE.NAME);
    }
}
