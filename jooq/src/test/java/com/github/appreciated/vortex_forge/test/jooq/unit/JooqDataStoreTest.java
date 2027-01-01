package com.github.appreciated.vortex_forge.test.jooq.unit;

import java.util.Map;
import java.util.Set;
import java.time.LocalDateTime;
import java.time.LocalDate;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.CalendarEventsRecord;
import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.JsonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.OrRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.ApiVersions;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jooq.models.tables.TestTable;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.TestTableRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqTenantDataStore;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static com.github.appreciated.vortex_forge.jooq.models.tables.CalendarEvents.CALENDAR_EVENTS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = JooqDataStoreTest.Config.class)
@TestPropertySource(properties = "spring.datasource.url=jdbc:sqlite::memory:")
@Transactional
class JooqDataStoreTest {

    @SpringBootApplication
    static class Config {
        @Bean
        public VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> configurationProvider() {
            Application application = mock(Application.class);
            when(application.apiVersions()).thenReturn(ApiVersions.startingWith("1"));
            return () -> application;
        }
    }

    @Autowired
    private DSLContext dslContext;

    private JooqDataStore<TestTableRecord> dataStore;

    @BeforeEach
    void setUp() {
        dataStore = new JooqDataStore<>(TestTableRecord.class, dslContext);
        // Create table for in-memory DB
        dslContext.execute("CREATE TABLE IF NOT EXISTS test_table (id " + generatedId() + ", name VARCHAR(255) NOT NULL, age INTEGER NOT NULL)");
        // Clear table
        dslContext.deleteFrom(TestTable.TEST_TABLE).execute();
    }

    @Test
    void testInsertAndGetById() {
        TestTableRecord record = dataStore.newInstance();
        record.setName("John");
        record.setAge(30);

        Object id = dataStore.insertRecord(record);
        assertNotNull(id);

        TestTableRecord fetched = dataStore.getRecordById(id);
        assertNotNull(fetched);
        assertEquals("John", fetched.getName());
        assertEquals(30, fetched.getAge());
    }

    @Test
    void testGetRecordsFromTable() {
        TestTableRecord record1 = dataStore.newInstance();
        record1.setName("Alice");
        record1.setAge(25);
        dataStore.insertRecord(record1);

        TestTableRecord record2 = dataStore.newInstance();
        record2.setName("Bob");
        record2.setAge(35);
        dataStore.insertRecord(record2);

        List<TestTableRecord> records = dataStore.getRecordsFromTable(0, 10);
        assertEquals(2, records.size());
    }

    @Test
    void testUpdateRecordById() {
        TestTableRecord record = dataStore.newInstance();
        record.setName("Charlie");
        record.setAge(40);
        Object id = dataStore.insertRecord(record);

        TestTableRecord update = dataStore.getRecordById(id);
        update.setAge(41);
        dataStore.updateRecordById(update);

        TestTableRecord fetched = dataStore.getRecordById(id);
        assertEquals(41, fetched.getAge());
    }

    @Test
    void testDeleteRecordById() {
        TestTableRecord record = dataStore.newInstance();
        record.setName("Dave");
        record.setAge(50);
        Object id = dataStore.insertRecord(record);

        dataStore.deleteRecordById(id);

        TestTableRecord fetched = dataStore.getRecordById(id);
        assertNull(fetched);
    }

    @Test
    void testHooks() {
        AtomicBoolean beforeCreate = new AtomicBoolean(false);
        AtomicBoolean afterCreate = new AtomicBoolean(false);
        AtomicBoolean beforeUpdate = new AtomicBoolean(false);
        AtomicBoolean afterUpdate = new AtomicBoolean(false);
        AtomicBoolean beforeDelete = new AtomicBoolean(false);
        AtomicBoolean afterDelete = new AtomicBoolean(false);

        DataStoreHooks<TestTableRecord> hooks = DataStoreHooks.<TestTableRecord>builder()
                .beforeCreate(r -> beforeCreate.set(true))
                .afterCreate(r -> afterCreate.set(true))
                .beforeUpdate(r -> beforeUpdate.set(true))
                .afterUpdate(r -> afterUpdate.set(true))
                .beforeDelete(r -> beforeDelete.set(true))
                .afterDelete(r -> afterDelete.set(true))
                .build();

        JooqDataStore<TestTableRecord> hookedStore = new JooqDataStore<>(TestTableRecord.class, dslContext, hooks);

        // Test Create
        TestTableRecord record = hookedStore.newInstance();
        record.setName("HookTest");
        record.setAge(10);
        Object id = hookedStore.insertRecord(record);

        assertTrue(beforeCreate.get(), "beforeCreate hook not called");
        assertTrue(afterCreate.get(), "afterCreate hook not called");

        // Test Update
        TestTableRecord update = hookedStore.getRecordById(id);
        update.setAge(11);
        hookedStore.updateRecordById(update);

        assertTrue(beforeUpdate.get(), "beforeUpdate hook not called");
        assertTrue(afterUpdate.get(), "afterUpdate hook not called");

        // Test Delete
        hookedStore.deleteRecordById(id);

        assertTrue(beforeDelete.get(), "beforeDelete hook not called");
        assertTrue(afterDelete.get(), "afterDelete hook not called");
    }

    @Test
    void deletingARecordRunsItsHooksOnce() {
        AtomicInteger calls = new AtomicInteger();
        JooqDataStore<TestTableRecord> hookedStore = new JooqDataStore<>(TestTableRecord.class, dslContext, DataStoreHooks.<TestTableRecord>builder()
                .beforeDelete(r -> calls.incrementAndGet())
                .afterDelete(r -> calls.incrementAndGet())
                .build());
        TestTableRecord record = hookedStore.newInstance();
        record.setName("HookTest");
        record.setAge(10);
        Object id = hookedStore.insertRecord(record);

        hookedStore.deleteRecord(hookedStore.getRecordById(id));

        assertEquals(2, calls.get());
    }

    @Test
    void recordsOutsideTheVisibleOnesCannotBeReadOrChanged() {
        insert("Visible", 10);
        Object hidden = insert("Hidden", 20);
        TestTableRecord hiddenRecord = dataStore.getRecordById(hidden);
        JooqDataStore<TestTableRecord> limited = new JooqDataStore<>(TestTableRecord.class, dslContext, new DataStoreHooks<>(),
                () -> TestTable.TEST_TABLE.NAME.eq("Visible"));
        List<RouteFilter<TableField<TestTableRecord, ?>>> noFilters = List.of();

        assertNull(limited.getRecordById(hidden));
        assertEquals(Set.of(hiddenRecord.getId()), dataStore.getRecordsByIds(List.of(hidden, -1)).keySet());
        assertEquals(Map.of(), limited.getRecordsByIds(List.of(hidden)));
        assertEquals(1, limited.count());
        assertEquals(1, limited.countWhereFiltersEqual(noFilters));
        assertEquals(0, limited.countWhereColumnLike(TestTable.TEST_TABLE.NAME, "Hid"));
        assertEquals(1, limited.getRecordsFromTable(0, 10).size());
        assertEquals(1, limited.getRecordsFromTableWhereFiltersEqual(noFilters, 0, 10).size());
        assertEquals(List.of(), limited.getRecordsFromTableWhereColumnEquals(TestTable.TEST_TABLE.AGE, 20, 0, 10));
        assertEquals(List.of(), limited.getRecordsFromTableWhereColumnEqualsOrdered(TestTable.TEST_TABLE.AGE, 20, TestTable.TEST_TABLE.ID, 0, 10));
        assertEquals(List.of(), limited.getRecordsFromTableWhereColumnLike(TestTable.TEST_TABLE.NAME, "Hid", 0, 10));
        assertEquals(List.of(), limited.getRecordsFromTableWhereColumnIn(TestTable.TEST_TABLE.NAME, List.of("Hidden"), 0, 10));
        assertEquals(List.of(), limited.getRecordsFromTableWhereColumnLikeAndFiltersEqual(TestTable.TEST_TABLE.NAME, "Hid", noFilters, 0, 10));
        assertEquals(0, limited.countWhereColumnLikeAndFiltersEqual(TestTable.TEST_TABLE.NAME, "Hid", noFilters));

        hiddenRecord.setAge(21);
        assertThrows(IllegalArgumentException.class, () -> limited.updateRecordById(hiddenRecord));
        assertFalse(limited.updateRecordByIdIfUnchanged(hiddenRecord, TestTable.TEST_TABLE.NAME, "Hidden"));
        limited.deleteRecordById(hidden);
        assertEquals(20, dataStore.getRecordById(hidden).getAge());
    }

    @Test
    void tenantsOnlyReachTheirOwnRecords() {
        var tenant = new AtomicReference<>(1);
        var store = new JooqTenantDataStore<>(TestTableRecord.class, dslContext, TestTable.TEST_TABLE.AGE, tenant::get);
        var own = store.newInstance();
        own.setName("Own");
        store.insertRecord(own);
        assertEquals(1, own.getAge());

        tenant.set(2);
        assertNull(store.getRecordById(own.getId()));
        assertEquals(0, store.count());
        own.setName("Taken");
        assertThrows(IllegalArgumentException.class, () -> store.updateRecordById(own));
        own.setAge(2);
        assertThrows(IllegalArgumentException.class, () -> store.updateRecordById(own));
        assertThrows(IllegalArgumentException.class, () -> store.insertRecord(new TestTableRecord(null, "Foreign", 1)));
        store.deleteRecordById(own.getId());

        tenant.set(1);
        assertEquals("Own", store.getRecordById(own.getId()).getName());
        assertThrows(IllegalArgumentException.class, () -> store.updateRecordById(own), "Records can't move to another tenant");

        tenant.set(null);
        assertThrows(IllegalStateException.class, store::count);
        assertThrows(IllegalStateException.class, () -> store.insertRecord(new TestTableRecord(null, "Nobody", 1)));
    }

    @Test
    void ordersFilteredRecordsAndPagesThroughThem() {
        insert("Card c", 30);
        insert("Card a", 10);
        insert("Card b", 20);
        insert("Other", 5);
        List<RouteFilter<TableField<TestTableRecord, ?>>> filters = List.of(new ContainsRouteFilter<>(TestTable.TEST_TABLE.NAME, "Card"));

        assertEquals(List.of(10, 20), orderedByAge(null, null, filters, 0));
        assertEquals(List.of(30), orderedByAge(null, null, filters, 2));
        assertEquals(List.of(20), orderedByAge(TestTable.TEST_TABLE.NAME, "B", filters, 0));
        assertEquals(List.of(30, 20), dataStore.getLastRecordsWhereFiltersEqual(filters, TestTable.TEST_TABLE.AGE, 2).stream().map(TestTableRecord::getAge).toList());
    }

    private List<Integer> orderedByAge(TableField<TestTableRecord, ?> searchField, String search, List<RouteFilter<TableField<TestTableRecord, ?>>> filters, int offset) {
        return dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(searchField, search, filters, TestTable.TEST_TABLE.AGE, offset, 2)
                .stream().map(TestTableRecord::getAge).toList();
    }

    private Object insert(String name, int age) {
        TestTableRecord record = dataStore.newInstance();
        record.setName(name);
        record.setAge(age);
        return dataStore.insertRecord(record);
    }

    @Test
    void searchIgnoresCase() {
        insert("Web Framework", 10);

        assertEquals(1, dataStore.getRecordsFromTableWhereColumnLike(TestTable.TEST_TABLE.NAME, "web", 0, 10).size());
        assertEquals(1, dataStore.countWhereColumnLike(TestTable.TEST_TABLE.NAME, "FRAME"));
        assertEquals(1, dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqual(TestTable.TEST_TABLE.NAME, "web", List.of(), 0, 10).size());
        assertEquals(1, dataStore.countWhereColumnLikeAndFiltersEqual(TestTable.TEST_TABLE.NAME, "web", List.of()));
    }

    @Test
    void recordsKeepTheirPlaceWhenTheyChange() {
        Object first = insert("First", 10);
        insert("Second", 10);
        TestTableRecord changed = dataStore.getRecordById(first);
        changed.setName("First again");
        dataStore.updateRecordById(changed);

        assertEquals(first, String.valueOf(dataStore.getRecordsFromTable(0, 1).getFirst().getId()));
        assertEquals(first, String.valueOf(dataStore.getRecordsFromTableWhereColumnEquals(TestTable.TEST_TABLE.AGE, 10, 0, 1).getFirst().getId()));
        assertEquals(first, String.valueOf(dataStore.getRecordsFromTableWhereColumnLike(TestTable.TEST_TABLE.NAME, "s", 0, 1).getFirst().getId()));
    }

    @Test
    void findsRecordsByTheIdOfTheUrl() {
        Object id = insert("John", 30);

        assertEquals("John", dataStore.getRecordById(String.valueOf(id)).getName());
    }

    @Test
    void periodMatchesRecordsThatTakePlacePartlyWithin() {
        dslContext.execute("CREATE TABLE calendar_events (id " + generatedId() + ", title VARCHAR(255) NOT NULL, start_date TIMESTAMP, end_date TIMESTAMP)");
        var events = new JooqDataStore<>(CalendarEventsRecord.class, dslContext);
        insertEvent(events, "before", 1, 3);
        insertEvent(events, "ends within", 9, 11);
        insertEvent(events, "within", 12, 13);
        insertEvent(events, "throughout", 5, 25);
        insertEvent(events, "without end", 14, null);
        insertEvent(events, "earlier without end", 5, null);
        insertEvent(events, "after", 21, 22);

        List<RouteFilter<TableField<CalendarEventsRecord, ?>>> withEnd = List.of(new PeriodRouteFilter<>(
                CALENDAR_EVENTS.START_DATE, CALENDAR_EVENTS.END_DATE, day(10), day(20)));
        assertEquals(List.of("ends within", "within", "throughout", "without end"),
                events.getRecordsFromTableWhereFiltersEqual(withEnd, 0, 10).stream().map(CalendarEventsRecord::getTitle).toList());
        assertEquals(4, events.countWhereFiltersEqual(withEnd));

        List<RouteFilter<TableField<CalendarEventsRecord, ?>>> startOnly = List.of(new PeriodRouteFilter<>(
                CALENDAR_EVENTS.START_DATE, null, day(10), day(20)));
        assertEquals(List.of("within", "without end"),
                events.getRecordsFromTableWhereFiltersEqual(startOnly, 0, 10).stream().map(CalendarEventsRecord::getTitle).toList());
    }

    private void insertEvent(JooqDataStore<CalendarEventsRecord> events, String title, int start, Integer end) {
        CalendarEventsRecord event = events.newInstance();
        event.setId(events.count() + 1);
        event.setTitle(title);
        event.setStartDate(day(start));
        event.setEndDate(end == null ? null : day(end));
        events.insertRecord(event);
    }

    private static LocalDateTime day(int day) {
        return LocalDate.of(2026, 5, day).atTime(9, 0);
    }

    @Test
    void jsonFilterMatchesInDatabase() {
        insert("{\"team\":\"core\",\"tier\":\"gold\"}", 10);
        insert("{\"team\":\"core-platform\",\"tier\":\"silver\"}", 20);
        insert("{\"team\":\"mobile\",\"tier\":\"gold\"}", 30);

        List<RouteFilter<TableField<TestTableRecord, ?>>> exact = List.of(
                JsonRouteFilter.equalsValue(TestTable.TEST_TABLE.NAME, "team", "core"));
        assertEquals(List.of(10), dataStore.getRecordsFromTableWhereFiltersEqual(exact, 0, 10)
                .stream().map(TestTableRecord::getAge).toList());
        assertEquals(1, dataStore.countWhereFiltersEqual(exact));

        List<RouteFilter<TableField<TestTableRecord, ?>>> contains = List.of(
                JsonRouteFilter.containsValue(TestTable.TEST_TABLE.NAME, "team", "CORE"));
        assertEquals(List.of(10, 20), dataStore.getRecordsFromTableWhereFiltersEqual(contains, 0, 10)
                .stream().map(TestTableRecord::getAge).toList());
        assertEquals(2, dataStore.countWhereFiltersEqual(contains));

        List<RouteFilter<TableField<TestTableRecord, ?>>> combined = List.of(
                JsonRouteFilter.equalsValue(TestTable.TEST_TABLE.NAME, "tier", "gold"),
                new StaticRouteFilter<>(TestTable.TEST_TABLE.AGE, 30));
        assertEquals(List.of(30), dataStore.getRecordsFromTableWhereFiltersEqual(combined, 0, 10)
                .stream().map(TestTableRecord::getAge).toList());
    }

    @Test
    void comparisonFilterMatchesAllOperators() {
        insert("Alpha", 10);
        insert("Beta", 20);
        insert("Gamma", 30);

        assertEquals(List.of(20, 30), dataStore.getRecordsFromTableWhereFiltersEqual(
                List.of(new ComparisonRouteFilter<>(TestTable.TEST_TABLE.AGE, ComparisonRouteFilter.Operator.GREATER_THAN, 10)), 0, 10)
                .stream().map(TestTableRecord::getAge).toList());
        assertEquals(List.of(10), dataStore.getRecordsFromTableWhereFiltersEqual(
                List.of(new ComparisonRouteFilter<>(TestTable.TEST_TABLE.AGE, ComparisonRouteFilter.Operator.LESS_THAN, 20)), 0, 10)
                .stream().map(TestTableRecord::getAge).toList());
        assertEquals(List.of(10, 30), dataStore.getRecordsFromTableWhereFiltersEqual(
                List.of(new ComparisonRouteFilter<>(TestTable.TEST_TABLE.NAME, ComparisonRouteFilter.Operator.NOT_EQUALS, "Beta")), 0, 10)
                .stream().map(TestTableRecord::getAge).toList());
        assertEquals(List.of(10), dataStore.getRecordsFromTableWhereFiltersEqual(
                List.of(new ComparisonRouteFilter<>(TestTable.TEST_TABLE.NAME, ComparisonRouteFilter.Operator.CONTAINS, "lph")), 0, 10)
                .stream().map(TestTableRecord::getAge).toList());
    }

    @Test
    void countsRecordsForEachValue() {
        insert("Alpha", 10);
        insert("Beta", 20);
        insert("Beta", 30);
        insert("", 30);

        assertEquals(new java.util.LinkedHashMap<>(Map.of("Beta", 2L)), dataStore.countValues(TestTable.TEST_TABLE.NAME, null, null, List.of(), 1));
        assertEquals(Map.of("Beta", 1L, "", 1L), dataStore.countValues(TestTable.TEST_TABLE.NAME, null, null,
                List.of(new ComparisonRouteFilter<>(TestTable.TEST_TABLE.AGE, ComparisonRouteFilter.Operator.AT_LEAST, "30")), 10));
        assertEquals(Map.of(20, 1L, 30, 1L), dataStore.countValues(TestTable.TEST_TABLE.AGE, TestTable.TEST_TABLE.NAME, "bet", List.of(), 10));
        assertEquals(2, dataStore.countWhereFiltersEqual(List.of(new ComparisonRouteFilter<>(TestTable.TEST_TABLE.AGE, ComparisonRouteFilter.Operator.AT_MOST, 20))));
        assertEquals(1, dataStore.countWhereFiltersEqual(List.of(new ComparisonRouteFilter<>(TestTable.TEST_TABLE.NAME, ComparisonRouteFilter.Operator.IS_EMPTY, null))));
    }

    @Test
    void orRouteFilterMatchesInDatabase() {
        insert("Alpha", 10);
        insert("Beta", 20);
        insert("Gamma", 30);

        List<RouteFilter<TableField<TestTableRecord, ?>>> orFilter = List.of(
                OrRouteFilter.of(
                        new StaticRouteFilter<>(TestTable.TEST_TABLE.NAME, "Alpha"),
                        new ComparisonRouteFilter<>(TestTable.TEST_TABLE.AGE, ComparisonRouteFilter.Operator.GREATER_THAN, 25)
                ));
        assertEquals(List.of(10, 30), dataStore.getRecordsFromTableWhereFiltersEqual(orFilter, 0, 10)
                .stream().map(TestTableRecord::getAge).toList());
        assertEquals(2, dataStore.countWhereFiltersEqual(orFilter));
    }

    String generatedId() {
        return "INTEGER PRIMARY KEY AUTOINCREMENT";
    }
}
