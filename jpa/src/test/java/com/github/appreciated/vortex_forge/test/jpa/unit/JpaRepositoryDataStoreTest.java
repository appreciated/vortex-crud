package com.github.appreciated.vortex_forge.test.jpa.unit;

import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.JsonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.OrRouteFilter;
import java.util.ArrayList;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreHook;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaTenantDataStore;
import com.github.appreciated.vortex_forge.jpa.service.datastore.JpaFieldTypeResolverService;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaWorkflowDataStore;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@EnableJpaRepositories
class JpaRepositoryDataStoreTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private JpaRepositoryDataStore<TestEntity> dataStore;

    @Autowired
    private TestRepository testRepository;

    @Autowired
    private JpaFieldTypeResolverService fieldTypeResolver;

    @Autowired
    private JpaFieldAnnotationRegistryService jpaFieldAnnotationRegistryService;

    @Autowired
    private VortexTransactions transactions;

    @BeforeEach
    void setUp() {
        createTestTable();
        dataStore = new JpaRepositoryDataStore(testRepository, jpaFieldAnnotationRegistryService);
    }

    @AfterEach
    void tearDown() {
        dropTestTable();
    }

    // Dynamically create a test table
    private void createTestTable() {
        transactionTemplate.executeWithoutResult(transactionStatus -> {
            entityManager.createNativeQuery("DROP TABLE IF EXISTS test_table").executeUpdate();
            entityManager.createNativeQuery("CREATE TABLE test_table (id " + generatedId() + ", name VARCHAR(255), age INT, active BOOLEAN DEFAULT FALSE NOT NULL, parent_id INT)")
                    .executeUpdate();
        });
    }

    // Drop the test table after each test
    private void dropTestTable() {
        transactionTemplate.executeWithoutResult(transactionStatus -> {
            entityManager.createNativeQuery("DROP TABLE IF EXISTS test_table").executeUpdate();
        });
    }

    @Test
    void aFailingHookUndoesTheWrite() {
        DataStoreHook<TestEntity> failing = entity -> {
            throw new IllegalStateException("hook");
        };
        TestEntity alice = new TestEntity();
        alice.setName("Alice");
        alice.setAge(25);
        var creating = withHooks(DataStoreHooks.<TestEntity>builder().beforeCreate(entity -> insertTestRecord("Log", 1)).afterCreate(failing));
        assertThrows(IllegalStateException.class, () -> creating.insertRecord(alice));
        assertEquals(0, dataStore.count());
        // The form keeps the record, and saving it again creates it
        assertNull(alice.getId());
        Object id = dataStore.insertRecord(alice);

        TestEntity changed = dataStore.copyForUpdate(dataStore.getRecordById(id));
        changed.setName("Bob");
        assertThrows(IllegalStateException.class, () -> withHooks(DataStoreHooks.<TestEntity>builder().afterUpdate(failing)).updateRecordById(changed));
        assertThrows(IllegalStateException.class, () -> withHooks(DataStoreHooks.<TestEntity>builder().afterDelete(failing)).deleteRecordById(id));
        assertEquals(List.of("Alice"), names(dataStore.getRecordsFromTable(0, 10)));
    }

    @Test
    void sideEffectsOfHooksWaitForTheCommit() {
        var sent = new ArrayList<String>();
        DataStoreHook<TestEntity> mail = entity -> transactions.afterCommit(() -> sent.add(entity.getName()));
        DataStoreHook<TestEntity> failing = entity -> {
            throw new IllegalStateException("hook");
        };
        TestEntity alice = new TestEntity();
        alice.setName("Alice");
        withHooks(DataStoreHooks.<TestEntity>builder().afterCreate(mail)).insertRecord(alice);
        TestEntity bob = new TestEntity();
        bob.setName("Bob");
        assertThrows(IllegalStateException.class,
                () -> withHooks(DataStoreHooks.<TestEntity>builder().afterCreate(mail).afterCreate(failing)).insertRecord(bob));
        assertEquals(List.of("Alice"), sent);
    }

    private JpaRepositoryDataStore<TestEntity> withHooks(DataStoreHooks.DataStoreHooksBuilder<TestEntity> hooks) {
        return new JpaRepositoryDataStore<>(testRepository, jpaFieldAnnotationRegistryService, hooks.build());
    }

    @Test
    void filteringByUnknownFieldFailsInsteadOfMatchingEveryRecord() {
        assertThrows(IllegalArgumentException.class,
                () -> dataStore.getRecordsFromTableWhereColumnEquals("nmae", "John Doe", 0, 1));
    }

    @Test
    void routeFiltersOnlyMatchRecordsWithTheirValue() {
        insertTestRecord("Alice", 25);
        insertTestRecord("Bob", 35);

        List<RouteFilter<String>> byName = List.of(new StaticRouteFilter<>("name", "Bob"));
        assertEquals(List.of(35), dataStore.getRecordsFromTableWhereFiltersEqual(byName, 0, 10).stream().map(TestEntity::getAge).toList());
        assertEquals(1, dataStore.countWhereFiltersEqual(byName));

        List<RouteFilter<String>> withoutValue = List.of(new StaticRouteFilter<>("name", null));
        assertEquals(List.of(), dataStore.getRecordsFromTableWhereFiltersEqual(withoutValue, 0, 10));
        assertEquals(0, dataStore.countWhereFiltersEqual(withoutValue));
    }

    @Test
    void primitivePropertiesDoNotAffectTheResult() {
        insertTestRecord("Alice", 25);
        insertTestRecord("Bob", 35);
        TestEntity parent = dataStore.getRecordById(2);
        parent.setActive(true);
        dataStore.updateRecordById(parent);
        TestEntity child = new TestEntity();
        child.setName("Carol");
        child.setAge(45);
        child.setParent(parent);
        dataStore.insertRecord(child);

        assertEquals(List.of("Bob"), names(dataStore.getRecordsFromTableWhereColumnEquals("name", "Bob", 0, 10)));
        assertEquals(List.of("Bob"), names(dataStore.getRecordsFromTableWhereColumnLike("name", "bo", 0, 10)));
        assertEquals(1, dataStore.countWhereColumnLike("name", "bo"));
        assertEquals(List.of("Carol"), names(dataStore.getRecordsFromTableWhereColumnEquals("parent", 2, 0, 10)));
        assertEquals(List.of("Carol"), names(dataStore.getRecordsFromTableWhereFiltersEqual(List.of(new StaticRouteFilter<>("parent", 2)), 0, 10)));
    }

    @Test
    void columnInOnlyMatchesTheGivenValues() {
        insertTestRecord("Alice", 25);
        insertTestRecord("Bob", 35);
        insertTestRecord("Carol", 45);

        assertEquals(List.of("Alice", "Carol"), names(dataStore.getRecordsFromTableWhereColumnIn("name", List.of("Alice", "Carol"), 0, 10)));
        assertEquals(List.of("Carol"), names(dataStore.getRecordsFromTableWhereColumnIn("name", List.of("Alice", "Carol"), 1, 10)));
        assertEquals(List.of(), names(dataStore.getRecordsFromTableWhereColumnIn("name", List.of(), 0, 10)));
    }

    private List<String> names(List<TestEntity> records) {
        return records.stream().map(TestEntity::getName).toList();
    }

    @Test
    void deleteHooksGetTheRecordOnce() {
        List<String> calls = new ArrayList<>();
        dataStore = new JpaRepositoryDataStore<>(testRepository, jpaFieldAnnotationRegistryService, DataStoreHooks.<TestEntity>builder()
                .beforeDelete(record -> calls.add("before " + record.getName()))
                .afterDelete(record -> calls.add("after " + record.getName()))
                .build());
        insertTestRecord("Alice", 25);
        insertTestRecord("Bob", 35);

        dataStore.deleteRecord(dataStore.getRecordById(1));
        dataStore.deleteRecordById(2);

        assertEquals(List.of("before Alice", "after Alice", "before Bob", "after Bob"), calls);
        assertEquals(0, dataStore.count());
    }

    @Test
    void testInsertRecord() {
        TestEntity values = new TestEntity();
        values.setName("John Doe");
        values.setAge(30);

        dataStore.insertRecord(values);

        List<TestEntity> records = dataStore.getRecordsFromTable(0, 10);
        assertEquals(1, records.size());

        TestEntity record = records.get(0);
        assertEquals("John Doe", record.getName());
        assertEquals(30, record.getAge());
    }

    @Test
    void testGetRecordsFromTable() {
        // Insert multiple records
        insertTestRecord("Alice", 25);
        insertTestRecord("Bob", 35);

        List<TestEntity> records = dataStore.getRecordsFromTable(0, 10);
        assertEquals(2, records.size());

        TestEntity firstRecord = records.get(0);
        assertEquals("Alice", firstRecord.getName());
        assertEquals(25, firstRecord.getAge());

        TestEntity secondRecord = records.get(1);
        assertEquals("Bob", secondRecord.getName());
        assertEquals(35, secondRecord.getAge());
    }

    @Test
    void testGetRecordById() {
        // Insert a record and retrieve it by ID
        insertTestRecord("Alice", 25);
        TestEntity record = dataStore.getRecordById(1);
        assertNotNull(record);
        assertEquals("Alice", record.getName());
        assertEquals(25, record.getAge());
    }

    @Test
    void testUpdateRecordById() {
        // Insert and update a record
        insertTestRecord("Alice", 25);
        TestEntity updatedValues = new TestEntity();
        updatedValues.setName("Alice Updated");
        updatedValues.setAge(30);

        dataStore.updateRecordById(1, updatedValues);

        TestEntity updatedRecord = dataStore.getRecordById(1);
        assertNotNull(updatedRecord);
        assertEquals("Alice Updated", updatedRecord.getName());
        assertEquals(30, updatedRecord.getAge());
    }

    @Test
    void testDeleteRecordById() {
        // Insert and delete a record
        insertTestRecord("Alice", 25);
        dataStore.deleteRecordById(1);

        TestEntity record = dataStore.getRecordById(1);
        assertNull(record);
    }

    // Utility method to insert a test record
    private void insertTestRecord(String name, int age) {
        TestEntity values = new TestEntity();
        values.setName(name);
        values.setAge(age);
        dataStore.insertRecord(values);
    }

    @Test
    void testCountRecords() {
        // Initial count should be 0
        int initialCount = dataStore.count();
        assertEquals(0, initialCount);

        // Insert records
        insertTestRecord("Alice", 25);
        insertTestRecord("Bob", 35);

        // Count after inserting records
        int countAfterInsert = dataStore.count();
        assertEquals(2, countAfterInsert);

        // Delete a record
        dataStore.deleteRecordById(1);

        // Count after deletion
        int countAfterDelete = dataStore.count();
        assertEquals(1, countAfterDelete);
    }

    @Test
    void ordersFilteredRecordsWithEmptyValuesLast() {
        insertTestRecord("Card c", 30);
        insertTestRecord("Card a", 10);
        insertTestRecord("Card b", 20);
        insertTestRecord("Other", 5);
        transactionTemplate.executeWithoutResult(status ->
                entityManager.createNativeQuery("INSERT INTO test_table (name, age) VALUES ('Card without age', NULL)").executeUpdate());
        List<RouteFilter<String>> filters = List.of(new ContainsRouteFilter<>("name", "Card"));

        assertEquals(List.of("Card a", "Card b"), names(orderedByAge(null, null, filters, 0)));
        assertEquals(List.of("Card c", "Card without age"), names(orderedByAge(null, null, filters, 2)));
        assertEquals(List.of("Card a"), names(orderedByAge("name", "CARD A", List.of(), 0)));
        assertEquals(List.of("Card c", "Card b", "Card a"), names(dataStore.getLastRecordsWhereFiltersEqual(filters, "age", 3)));
    }

    private List<TestEntity> orderedByAge(String searchField, String search, List<RouteFilter<String>> filters, int offset) {
        return dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(searchField, search, filters, "age", offset, 2);
    }

    @Test
    void recordsOutsideTheVisibleOnesCannotBeReadOrChanged() {
        insertTestRecord("Visible", 10);
        insertTestRecord("Hidden", 20);
        TestEntity hidden = dataStore.getRecordById(2);
        JpaRepositoryDataStore<TestEntity> filtered = new JpaRepositoryDataStore<>(testRepository, jpaFieldAnnotationRegistryService, new DataStoreHooks<>(),
                (record, query, builder) -> builder.equal(record.get("name"), "Visible"));
        List<RouteFilter<String>> noFilters = List.of();

        assertNull(filtered.getRecordById(2));
        assertEquals(List.of("Visible", "Hidden"), dataStore.getRecordsByIds(List.of(1, 2, 3)).values().stream().map(TestEntity::getName).sorted(java.util.Comparator.reverseOrder()).toList());
        assertEquals(List.of("Visible"), filtered.getRecordsByIds(List.of(1, 2)).values().stream().map(TestEntity::getName).toList());
        assertEquals("Visible", filtered.getRecordById(1).getName());
        assertEquals(1, filtered.count());
        assertEquals(1, filtered.countWhereFiltersEqual(noFilters));
        assertEquals(0, filtered.countWhereColumnLike("name", "Hid"));
        assertEquals(0, filtered.countWhereColumnLikeAndFiltersEqual("name", "Hid", noFilters));
        assertEquals(List.of("Visible"), names(filtered.getRecordsFromTable(0, 10)));
        assertEquals(List.of("Visible"), names(filtered.getRecordsFromTableWhereFiltersEqual(noFilters, 0, 10)));
        assertEquals(List.of("Visible"), names(filtered.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(null, null, noFilters, "age", 0, 10)));
        assertEquals(List.of(), filtered.getRecordsFromTableWhereColumnEquals("age", 20, 0, 10));
        assertEquals(List.of(), filtered.getRecordsFromTableWhereColumnEqualsOrdered("age", 20, "id", 0, 10));
        assertEquals(List.of(), filtered.getRecordsFromTableWhereColumnLike("name", "Hid", 0, 10));
        assertEquals(List.of(), filtered.getRecordsFromTableWhereColumnIn("name", List.of("Hidden"), 0, 10));
        assertEquals(List.of(), filtered.getRecordsFromTableWhereColumnLikeAndFiltersEqual("name", "Hid", noFilters, 0, 10));

        hidden.setAge(21);
        assertThrows(IllegalArgumentException.class, () -> filtered.updateRecordById(hidden));
        assertFalse(filtered.updateRecordByIdIfUnchanged(hidden, "name", "Hidden"));
        filtered.deleteRecordById(2);
        assertEquals(20, dataStore.getRecordById(2).getAge());
    }

    @Test
    void tenantsOnlyReachTheirOwnRecords() {
        var tenant = new AtomicReference<>(1);
        var store = new JpaTenantDataStore<>(testRepository, jpaFieldAnnotationRegistryService, "age", tenant::get);
        TestEntity own = new TestEntity();
        own.setName("Own");
        store.insertRecord(own);
        assertEquals(1, own.getAge());

        tenant.set(2);
        assertNull(store.getRecordById(own.getId()));
        assertEquals(0, store.count());
        assertThrows(IllegalArgumentException.class, () -> store.updateRecordById(own));
        TestEntity child = new TestEntity();
        child.setName("Child");
        child.setParent(own);
        assertThrows(IllegalArgumentException.class, () -> store.insertRecord(child));
        own.setAge(2);
        assertThrows(IllegalArgumentException.class, () -> store.updateRecordById(own));
        store.deleteRecordById(own.getId());

        tenant.set(1);
        assertEquals("Own", store.getRecordById(own.getId()).getName());
        assertThrows(IllegalArgumentException.class, () -> store.updateRecordById(own), "Records can't move to another tenant");

        tenant.set(null);
        assertThrows(InvalidDataAccessApiUsageException.class, store::count);
    }

    @Test
    void searchIgnoresCase() {
        insertTestRecord("Web Framework", 10);

        assertEquals(1, dataStore.getRecordsFromTableWhereColumnLike("name", "web", 0, 10).size());
        assertEquals(1, dataStore.countWhereColumnLike("name", "FRAME"));
    }

    @Test
    void readingCanStartAtAnyRecord() {
        for (String name : List.of("First", "Second", "Third", "Fourth")) {
            insertTestRecord(name, 10);
        }

        assertEquals(List.of("Second", "Third"), dataStore.getRecordsFromTable(1, 2).stream().map(TestEntity::getName).toList());
        assertEquals(List.of("Second", "Third"), dataStore.getRecordsFromTableWhereColumnEquals("age", 10, 1, 2).stream().map(TestEntity::getName).toList());
    }

    @Test
    void comparingEqualValuesRespectsCase() {
        insertTestRecord("Max", 10);

        assertEquals(1, dataStore.getRecordsFromTableWhereColumnEquals("name", "Max", 0, 10).size());
        assertEquals(0, dataStore.getRecordsFromTableWhereColumnEquals("name", "max", 0, 10).size());
    }

    @Test
    void recordsKeepTheirPlaceWhenTheyChange() {
        insertTestRecord("First", 10);
        insertTestRecord("Second", 10);
        TestEntity changed = dataStore.getRecordById(1);
        changed.setName("First again");
        dataStore.updateRecordById(changed);

        assertEquals(1, dataStore.getRecordsFromTable(0, 1).getFirst().getId());
        assertEquals(1, dataStore.getRecordsFromTableWhereColumnEquals("age", 10, 0, 1).getFirst().getId());
        assertEquals(1, dataStore.getRecordsFromTableWhereColumnLike("name", "s", 0, 1).getFirst().getId());
    }

    @Test
    void conditionalUpdateChecksExpectedValueAndRunsHooks() {
        List<String> events = new ArrayList<>();
        var hooked = new JpaRepositoryDataStore<>(testRepository, jpaFieldAnnotationRegistryService,
                DataStoreHooks.<TestEntity>builder()
                        .beforeUpdate(entity -> events.add("before:" + entity.getName()))
                        .afterUpdate(entity -> events.add("after:" + entity.getName()))
                        .build());

        assertTrue(hooked.supportsConditionalUpdate("name"));
        assertFalse(hooked.supportsConditionalUpdate("missing"));

        insertTestRecord("open", 10);
        TestEntity record = hooked.getRecordById(1);
        record.setName("in_progress");
        assertTrue(hooked.updateRecordByIdIfUnchanged(record, "name", "open"));
        assertEquals("in_progress", hooked.getRecordById(1).getName());
        assertEquals(List.of("before:in_progress", "after:in_progress"), events);

        events.clear();
        record.setName("done");
        assertFalse(hooked.updateRecordByIdIfUnchanged(record, "name", "open"));
        assertEquals("in_progress", hooked.getRecordById(1).getName());
        assertEquals(List.of("before:done"), events);

        record.setName(null);
        assertTrue(hooked.updateRecordByIdIfUnchanged(record, "name", "in_progress"));
        assertNull(hooked.getRecordById(1).getName());
        record.setName("reopened");
        assertTrue(hooked.updateRecordByIdIfUnchanged(record, "name", null));
        assertEquals("reopened", hooked.getRecordById(1).getName());
    }

    @Test
    void jpaWorkflowDataStoreEnforcesTransitionsAndGuardsConcurrentChanges() {
        List<String> actions = new ArrayList<>();
        var workflow = StateWorkflow.<String, TestEntity>builder()
                .transition("open", "in_progress", rule -> rule.action(transition -> actions.add("started:" + transition.context().getAge())))
                .transition("in_progress", "done")
                .build();
        var workflowStore = JpaWorkflowDataStore.of(dataStore, "name", TestEntity::getName, workflow, transactions);

        insertTestRecord("open", 5);
        TestEntity task = workflowStore.getRecordById(1);
        task.setName("done");
        assertThrows(HookValidationException.class, () -> workflowStore.updateRecordById(task));
        assertEquals("open", dataStore.getRecordById(1).getName());

        task.setName("in_progress");
        workflowStore.updateRecordById(task);
        assertEquals("in_progress", dataStore.getRecordById(1).getName());
        assertEquals(List.of("started:5"), actions);

        TestEntity stale = workflowStore.copyForUpdate(dataStore.getRecordById(1));
        stale.setName("in_progress");
        assertFalse(workflowStore.updateRecordByIdIfUnchanged(stale, "name", "open"));
        assertEquals("in_progress", dataStore.getRecordById(1).getName());
    }

    @Test
    void jsonFilterMatchesInDatabase() {
        insertTestRecord("{\"team\":\"core\",\"tier\":\"gold\"}", 10);
        insertTestRecord("{\"team\":\"core-platform\",\"tier\":\"silver\"}", 20);
        insertTestRecord("{\"team\":\"mobile\",\"tier\":\"gold\"}", 30);

        List<RouteFilter<String>> exact = List.of(JsonRouteFilter.equalsValue("name", "team", "core"));
        assertEquals(List.of(10), dataStore.getRecordsFromTableWhereFiltersEqual(exact, 0, 10)
                .stream().map(TestEntity::getAge).toList());
        assertEquals(1, dataStore.countWhereFiltersEqual(exact));

        List<RouteFilter<String>> contains = List.of(JsonRouteFilter.containsValue("name", "team", "CORE"));
        assertEquals(List.of(10, 20), dataStore.getRecordsFromTableWhereFiltersEqual(contains, 0, 10)
                .stream().map(TestEntity::getAge).toList());
        assertEquals(2, dataStore.countWhereFiltersEqual(contains));

        List<RouteFilter<String>> combined = List.of(
                JsonRouteFilter.equalsValue("name", "tier", "gold"),
                new StaticRouteFilter<>("age", 30));
        assertEquals(List.of(30), dataStore.getRecordsFromTableWhereFiltersEqual(combined, 0, 10)
                .stream().map(TestEntity::getAge).toList());
    }

    @Test
    void comparisonFilterMatchesAllOperators() {
        insertTestRecord("Alpha", 10);
        insertTestRecord("Beta", 20);
        insertTestRecord("Gamma", 30);

        assertEquals(List.of(20, 30), dataStore.getRecordsFromTableWhereFiltersEqual(
                List.of(new ComparisonRouteFilter<>("age", ComparisonRouteFilter.Operator.GREATER_THAN, 10)), 0, 10)
                .stream().map(TestEntity::getAge).toList());
        assertEquals(List.of(10), dataStore.getRecordsFromTableWhereFiltersEqual(
                List.of(new ComparisonRouteFilter<>("age", ComparisonRouteFilter.Operator.LESS_THAN, 20)), 0, 10)
                .stream().map(TestEntity::getAge).toList());
        assertEquals(List.of(10, 30), dataStore.getRecordsFromTableWhereFiltersEqual(
                List.of(new ComparisonRouteFilter<>("name", ComparisonRouteFilter.Operator.NOT_EQUALS, "Beta")), 0, 10)
                .stream().map(TestEntity::getAge).toList());
        assertEquals(List.of(10), dataStore.getRecordsFromTableWhereFiltersEqual(
                List.of(new ComparisonRouteFilter<>("name", ComparisonRouteFilter.Operator.CONTAINS, "lph")), 0, 10)
                .stream().map(TestEntity::getAge).toList());
    }

    @Test
    void countsRecordsForEachValue() {
        insertTestRecord("Alpha", 10);
        insertTestRecord("Beta", 20);
        insertTestRecord("Beta", 30);
        insertTestRecord("", 30);

        assertEquals(java.util.Map.of("Beta", 2L), dataStore.countValues("name", null, null, List.of(), 1));
        assertEquals(java.util.Map.of("Beta", 1L, "", 1L), dataStore.countValues("name", null, null,
                List.of(new ComparisonRouteFilter<>("age", ComparisonRouteFilter.Operator.AT_LEAST, "30")), 10));
        assertEquals(java.util.Map.of(20, 1L, 30, 1L), dataStore.countValues("age", "name", "bet", List.of(), 10));
        assertEquals(2, dataStore.countWhereFiltersEqual(List.of(new ComparisonRouteFilter<>("age", ComparisonRouteFilter.Operator.AT_MOST, 20))));
        assertEquals(1, dataStore.countWhereFiltersEqual(List.of(new ComparisonRouteFilter<>("name", ComparisonRouteFilter.Operator.IS_EMPTY, null))));
    }

    @Test
    void orRouteFilterMatchesInDatabase() {
        insertTestRecord("Alpha", 10);
        insertTestRecord("Beta", 20);
        insertTestRecord("Gamma", 30);

        List<RouteFilter<String>> orFilter = List.of(
                OrRouteFilter.of(
                        new StaticRouteFilter<>("name", "Alpha"),
                        new ComparisonRouteFilter<>("age", ComparisonRouteFilter.Operator.GREATER_THAN, 25)
                ));
        assertEquals(List.of(10, 30), dataStore.getRecordsFromTableWhereFiltersEqual(orFilter, 0, 10)
                .stream().map(TestEntity::getAge).toList());
        assertEquals(2, dataStore.countWhereFiltersEqual(orFilter));
    }

    String generatedId() {
        return "INTEGER PRIMARY KEY AUTOINCREMENT";
    }
}
