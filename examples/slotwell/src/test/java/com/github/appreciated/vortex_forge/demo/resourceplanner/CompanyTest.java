package com.github.appreciated.vortex_forge.demo.resourceplanner;

import com.github.appreciated.vortex_forge.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.data_provider.ReferenceDataProvider;
import com.vaadin.flow.data.provider.Query;
import java.util.Arrays;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.ChangeLogRecord;
import com.github.appreciated.vortex_forge.core.config.model.CalendarRoute;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.CustomerRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_forge.test.ApiContract;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.jayway.jsonpath.JsonPath;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.Staff.HARBOR;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.Staff.LINDENHOF;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

/** Nobody reaches the records of another company, neither in the datastores and links nor with an API key. */
@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CompanyTest {
    private static final List<String> STORES = List.of("appointments", "customers", "absences", "persons", "rooms", "types", "email-templates", "settings");
    private static final String HARBOR_KEY = "slotwell-demo-key-harbor";
    private static final String LINDENHOF_KEY = "slotwell-demo-key-lindenhof";

    @Autowired VortexConfigService<?, ?, ?> config;
    @Autowired AppointmentBusinessService bookings;
    @Autowired DSLContext dsl;
    @LocalServerPort int port;

    @BeforeEach
    void clearCalendars() {
        Staff.clearCalendars(dsl);
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void staffOnlySeeTheirOwnCompany() {
        for (String name : STORES) {
            SecurityContextHolder.clearContext();
            assertThrows(IllegalStateException.class, () -> store(name).count(), name);
            Staff.signInAtHarbor();
            int harbor = store(name).count();
            Staff.signIn("staff@lindenhof.example");
            int lindenhof = store(name).count();
            Staff.signIn("staff@clipper.example");
            int clipper = store(name).count();
            assertEquals(dsl.fetchCount(store(name).newInstance().getTable()), harbor + lindenhof + clipper, name);
        }
    }

    @Test
    void specialistsCanShowOnlyTheirOwnAppointments() {
        var calendar = (CalendarRoute<?, ?, ?>) config.configuration().routes().get("appointments");
        var mine = calendar.filterToggles().getFirst();
        Staff.signIn("staff1@example.com");
        assertEquals(2, mine.filter().value());
        assertTrue(mine.isAvailable());
        Staff.signInAtHarbor();
        assertFalse(mine.isAvailable(), "The admin is no specialist");
    }

    @Test
    void trashAndHistoryAreKeptApart() {
        Staff.signInAtHarbor();
        var customers = store("customers");
        int id = ((CustomerRecord) customers.getRecordsFromTable(0, 1).getFirst()).getId();
        int count = customers.count();
        customers.deleteRecordById(id);
        assertEquals(count - 1, customers.count());
        assertEquals(1, customers.trash().count());
        assertEquals(1, customers.history().entries(id, 10).size());

        Staff.signIn("staff@lindenhof.example");
        assertEquals(0, customers.trash().count());
        assertEquals(List.of(), customers.history().entries(id, 10));
        customers.trash().restoreRecordById(id);
        customers.trash().deleteRecordById(id);

        Staff.signInAtHarbor();
        customers.trash().restoreRecordById(id);
        assertEquals(count, customers.count());
        assertEquals(2, customers.history().entries(id, 10).size());
    }

    @Test
    void referencesToOtherCompaniesAreRejected() {
        Staff.signIn("staff@lindenhof.example");
        var appointment = new AppointmentRecord();
        appointment.setAppointmentTypeId(1);
        appointment.setStartTime(LocalDate.now().plusDays(40).atTime(10, 0));
        appointment.setEndTime(appointment.getStartTime().plusHours(1));
        appointment.setStatus("CONFIRMED");
        assertThrows(IllegalArgumentException.class, () -> store("appointments").insertRecord(appointment));
        appointment.setAppointmentTypeId(bookings.activeTypes(LINDENHOF, "", 0, 1).getFirst().getId());
        assertNotNull(store("appointments").insertRecord(appointment));
        assertEquals(LINDENHOF, appointment.getCompanyId());
    }

    @Test
    void guestsBecomeCustomersOfTheCompanyTheyBookAt() {
        var service = bookings.activeTypes(LINDENHOF, "", 0, 1).getFirst();
        assertTrue(bookings.activeType(HARBOR, service.getId()).isEmpty());
        assertEquals(List.of(), bookings.specialists(HARBOR, service.getId()));
        var person = bookings.specialists(LINDENHOF, service.getId()).getFirst();
        var slots = bookings.availableSlots(LINDENHOF, service.getId(), person.getId(), LocalDate.now().plusDays(40));

        // Somebody of another company may be signed in and use the link
        Staff.signInAtHarbor();
        var first = bookings.bookGuest(LINDENHOF, service.getId(), person.getId(), slots.getFirst(), "New Guest", "New.Guest@example.com");
        var second = bookings.bookGuest(LINDENHOF, service.getId(), person.getId(), slots.getLast(), "New Guest", "new.guest@example.com");
        assertEquals(first.getCustomerId(), second.getCustomerId());
        assertNull(store("customers").getRecordById(first.getCustomerId()));
        assertEquals(LINDENHOF, bookings.changeable(first.getCancellationToken()).orElseThrow().getCompanyId());

        Staff.signIn("staff@lindenhof.example");
        assertEquals("New Guest", ((CustomerRecord) store("customers").getRecordById(first.getCustomerId())).getName());
        assertTrue(bookings.cancel(first.getCancellationToken()));
    }

    @Test
    void removingTheCustomerAlsoRemovesTheirNameAndEmail() {
        Staff.signInAtHarbor();
        var appointments = store("appointments");
        var appointment = (AppointmentRecord) appointments.newInstance();
        appointment.setStartTime(LocalDate.now().plusDays(50).atTime(9, 0));
        appointment.setEndTime(appointment.getStartTime().plusHours(1));
        appointment.setAppointmentTypeId(bookings.activeTypes(HARBOR, "", 0, 1).getFirst().getId());
        appointment.setCustomerName("Somebody");
        appointment.setCustomerEmail("somebody@example.com");
        appointments.insertRecord(appointment);
        int id = appointment.getId();
        appointment = (AppointmentRecord) appointments.getRecordById(id);
        assertNotNull(appointment.getCustomerId());
        appointment.setCustomerId(null);
        appointments.updateRecordById(appointment);
        var saved = (AppointmentRecord) appointments.getRecordById(id);
        assertNull(saved.getCustomerId());
        assertNull(saved.getCustomerName());
        assertNull(saved.getCustomerEmail());

        // Another email address, for example through the API, names another customer
        saved.setCustomerEmail("somebody.else@example.com");
        appointments.updateRecordById(saved);
        assertNotNull(((AppointmentRecord) appointments.getRecordById(id)).getCustomerId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void customersAreOfferedByNameAndFoundDespiteTypos() {
        for (int company : List.of(HARBOR, LINDENHOF)) {
            dsl.insertInto(CUSTOMER).set(CUSTOMER.COMPANY_ID, company).set(CUSTOMER.NAME, "Jonathan Kowalczyk").set(CUSTOMER.EMAIL, "jk" + company + "@example.net").execute();
        }
        dsl.insertInto(CUSTOMER).set(CUSTOMER.COMPANY_ID, HARBOR).set(CUSTOMER.NAME, "Kowalczyk, deleted").set(CUSTOMER.DELETED_AT, LocalDate.now().atStartOfDay()).execute();
        dsl.insertInto(CUSTOMER).set(CUSTOMER.COMPANY_ID, HARBOR).set(CUSTOMER.NAME, "Kowa 100%").execute();
        Staff.signInAtHarbor();
        var reference = (ReferenceField<?, TableField<?, ?>, ?>) ((RouteRenderer<?, TableField<?, ?>, ?>) config.configuration().routes().get("appointments"))
                .dataStoreConfig().fields().get(APPOINTMENT.CUSTOMER_ID);
        var offered = new ReferenceDataProvider<>(reference, List.of());

        assertEquals(List.of("Jonathan Kowalczyk"), names(offered, "Kowalczik"));
        assertEquals(List.of("Jonathan Kowalczyk"), names(offered, "jk" + HARBOR + "@"));
        assertEquals(List.of(), names(offered, "jk" + LINDENHOF + "@"));
        assertEquals(List.of("Kowa 100%"), names(offered, "00%"));
        assertEquals("Kowa 100%", names(offered, "kowa").getFirst(), "names that start with the text come first");
        assertEquals(List.of(), names(offered, "ko"), "too short");
        var first = names(offered, "");
        assertEquals(20, first.size());
        assertEquals(dsl.select(CUSTOMER.NAME).from(CUSTOMER).where(CUSTOMER.COMPANY_ID.eq(HARBOR), CUSTOMER.DELETED_AT.isNull())
                .orderBy(CUSTOMER.NAME, CUSTOMER.ID).limit(20).fetch(CUSTOMER.NAME), first);
        dsl.deleteFrom(CUSTOMER).where(CUSTOMER.NAME.startsWith("Kowa").or(CUSTOMER.NAME.eq("Jonathan Kowalczyk"))).execute();
    }

    private static List<String> names(ReferenceDataProvider<?> offered, String text) {
        return offered.fetch(new Query<>(0, 20, List.of(), null, text)).map(row -> ((CustomerRecord) row).getName()).toList();
    }

    @Test
    void allSampleAppointmentsHaveACustomer() {
        assertEquals(0, dsl.fetchCount(APPOINTMENT, APPOINTMENT.CUSTOMER_ID.isNull().and(APPOINTMENT.CREATED_BY_USER_ID.isNotNull().or(APPOINTMENT.CANCELLATION_TOKEN.isNull()))));
    }

    @Test
    void apiKeysOnlyReachTheCompanyOfTheirUser() throws Exception {
        for (String resource : List.of("appointments", "customers", "services", "specialists", "rooms")) {
            var harbor = send("GET", "/api/rest/" + resource, HARBOR_KEY, null);
            assertEquals(200, harbor.statusCode(), harbor.body());
            int id = JsonPath.read(harbor.body(), "$.items[0].id");
            assertEquals(200, send("GET", "/api/rest/" + resource + "/" + id, HARBOR_KEY, null).statusCode());
            assertEquals(404, send("GET", "/api/rest/" + resource + "/" + id, LINDENHOF_KEY, null).statusCode(), resource);
            List<Integer> others = JsonPath.read(send("GET", "/api/rest/" + resource + "?size=200", LINDENHOF_KEY, null).body(), "$.items[*].id");
            assertFalse(others.isEmpty());
            assertFalse(others.contains(id), resource);
        }
        assertEquals(401, send("GET", "/api/rest/customers", "unknown", null).statusCode());

        int customer = JsonPath.read(send("GET", "/api/rest/customers", HARBOR_KEY, null).body(), "$.items[0].id");
        String rename = "{\"name\": \"Taken over\"}";
        assertEquals(404, send("PATCH", "/api/rest/customers/" + customer, LINDENHOF_KEY, rename).statusCode());
        var hidden = send("POST", "/api/graphql", LINDENHOF_KEY, "{\"query\": \"{ customersById(id: \\\"" + customer + "\\\") { name } }\"}");
        assertFalse(hidden.body().contains("\"name\":\""), hidden.body());
        assertNotEquals("Taken over", dsl.fetchValue(CUSTOMER.NAME, CUSTOMER.ID.eq(customer)));
    }

    @Test
    void changesThroughTheApiAreRecordedWithTheKey() throws Exception {
        int id = dsl.insertInto(CUSTOMER).set(CUSTOMER.COMPANY_ID, HARBOR).set(CUSTOMER.NAME, "Api Customer").returning(CUSTOMER.ID).fetchSingle().getId();
        assertEquals(200, send("PATCH", "/api/rest/customers/" + id, HARBOR_KEY, "{\"name\": \"Renamed\"}").statusCode());
        var graphql = send("POST", "/api/graphql", HARBOR_KEY, "{\"query\": \"mutation { updateCustomers(id: \\\"" + id + "\\\", input: {name: \\\"Renamed again\\\"}) { name } }\"}");
        assertFalse(graphql.body().contains("errors"), graphql.body());

        Staff.signInAtHarbor();
        var customers = store("customers");
        var customer = (CustomerRecord) customers.getRecordById(id);
        customer.setName("By hand");
        customers.updateRecordById(customer);

        String key = dsl.select(USER_API_KEY.TITLE).from(USER_API_KEY).join(USERS).on(USERS.ID.eq(USER_API_KEY.USER_ID))
                .where(USERS.USERNAME.eq("max@mustermann.de")).fetchSingle().value1();
        var entries = customers.history().entries(id, 10).stream().map(ChangeLogRecord.class::cast).toList();
        assertEquals(List.of("UPDATED", "UPDATED", "UPDATED"), entries.stream().map(ChangeLogRecord::getType).toList());
        assertEquals(Arrays.asList(null, key, key), entries.stream().map(ChangeLogRecord::getApiKey).toList());
        assertEquals(List.of(1, 1, 1), entries.stream().map(ChangeLogRecord::getUserId).toList());
        assertTrue(entries.getLast().getChanges().contains("\"from\":\"Api Customer\",\"to\":\"Renamed\""), entries.getLast().getChanges());
    }

    @Test
    void appointmentsOfTheApiFollowTheSameRules() throws Exception {
        String day = LocalDate.now().plusDays(41).toString();
        int lindenhofService = JsonPath.read(send("GET", "/api/rest/services", LINDENHOF_KEY, null).body(), "$.items[0].id");
        String appointment = "{\"start\": \"" + day + "T10:00:00\", \"end\": \"" + day + "T11:00:00\", \"service\": %d, \"specialist\": 1, "
                + "\"customerName\": \"Api Guest\", \"customerEmail\": \"api.guest@example.com\", \"status\": \"CONFIRMED\"}";
        assertEquals(400, send("POST", "/api/rest/appointments", HARBOR_KEY, appointment.formatted(lindenhofService)).statusCode());
        assertEquals(400, send("POST", "/api/rest/appointments", LINDENHOF_KEY, appointment.formatted(lindenhofService)).statusCode(), "The specialist is from another company");

        var created = send("POST", "/api/rest/appointments", HARBOR_KEY, appointment.formatted(1));
        assertEquals(201, created.statusCode(), created.body());
        assertNotNull(JsonPath.read(created.body(), "$.customer"), "The guest becomes a customer");
        assertEquals(400, send("POST", "/api/rest/appointments", HARBOR_KEY, appointment.formatted(1)).statusCode(), "The time is taken");
    }

    @Test
    void apiOnlyChangesOnPurpose() throws Exception {
        Path directory = Path.of("src/test/api/2027-01-01");
        ApiContract.verifyJson(directory.resolve("openapi.json"), send("GET", "/api/rest/openapi.json", HARBOR_KEY, null).body());
        ApiContract.verify(directory.resolve("schema.graphqls"), send("GET", "/api/graphql/schema.graphqls", HARBOR_KEY, null).body());
    }

    @SuppressWarnings("unchecked")
    private VortexDataStore<TableField<?, ?>, TableRecord<?>> store(String route) {
        return (VortexDataStore<TableField<?, ?>, TableRecord<?>>) config.configuration().routes().get(route).dataStoreInstance();
    }

    private HttpResponse<String> send(String method, String path, String key, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + key)
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }
}
