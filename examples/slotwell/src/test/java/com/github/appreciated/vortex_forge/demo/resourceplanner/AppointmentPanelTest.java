package com.github.appreciated.vortex_forge.demo.resourceplanner;

import java.util.List;
import com.github.appreciated.vortex_forge.core.config.model.RecordHistory;
import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ContextConfiguration;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.APPOINTMENT;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.APPOINTMENT_TYPE;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.CHANGE_LOG;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.CUSTOMER;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.PERSON_APPOINTMENT_TYPE;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.PERSON;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.ROOM;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@ContextConfiguration(initializers = OwnDatabase.class)
class AppointmentPanelTest extends BaseUITest {

    @LocalServerPort
    private int port;

    @Autowired
    private DSLContext dsl;

    private int appointment;

    @Test
    void cancellingAnAppointmentIsInTheMenuOfThePanel() {
        openAppointment();
        Locator panel = page.locator("aside.vortex-right-dock");
        assertThat(panel).isVisible();
        Locator cancel = page.locator("vaadin-button", new Page.LocatorOptions().setHasText("Cancel appointment"));
        assertThat(cancel).isHidden();
        panel.locator(".vortex-form-menu").click();
        assertThat(cancel).isVisible();
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/appointment-panel.png")));
        cancel.click();
        assertThat(panel).isHidden();
        assertEquals("CANCELLED", dsl.fetchValue(APPOINTMENT.STATUS, APPOINTMENT.ID.eq(appointment)));

        page.getByText("Panel Guest").first().click();
        assertThat(panel.getByText("Room", new Locator.GetByTextOptions().setExact(true))).isVisible();
        assertThat(panel.getByText("Status", new Locator.GetByTextOptions().setExact(true))).hasCount(0);
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/appointment-cancelled.png")));
        panel.locator(".vortex-history-button").click();
        Locator change = page.locator(".vortex-history-change");
        assertThat(change).hasCount(1);
        assertThat(change).containsText("Status");
        assertThat(change).containsText("Cancelled");
        page.keyboard().press("Escape");
        page.locator("vaadin-button", new Page.LocatorOptions().setHasText("Reopen appointment")).click();
        assertThat(panel).isHidden();
        assertEquals("CONFIRMED", dsl.fetchValue(APPOINTMENT.STATUS, APPOINTMENT.ID.eq(appointment)));
    }

    @Test
    void addsAMissingCustomerWhileBooking() {
        openAppointment();
        Locator panel = page.locator("aside.vortex-right-dock");
        Locator customer = panel.getByRole(AriaRole.COMBOBOX, new Locator.GetByRoleOptions().setName("Customer"));
        assertThat(customer).hasAttribute("placeholder", "Panel Guest");
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/appointment-customer.png")));
        customer.fill("Nora Winter");
        customer.press("Enter");

        Locator dialog = page.getByRole(AriaRole.DIALOG);
        assertThat(dialog.getByLabel("Name")).hasValue("Nora Winter");
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/appointment-new-customer.png")));
        dialog.getByLabel("Email").fill("nora.winter@example.com");
        dialog.getByText("Save").click();
        assertThat(dialog).hasCount(0);
        assertThat(customer).hasValue("Nora Winter, nora.winter@example.com");
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/appointment-customer-added.png")));
        panel.getByText("Save").click();
        assertThat(panel).isHidden();
        assertThat(page.getByText("Nora Winter").first()).isVisible();

        var saved = dsl.fetchSingle(APPOINTMENT, APPOINTMENT.ID.eq(appointment));
        assertEquals("nora.winter@example.com", saved.getCustomerEmail());
        assertEquals("Nora Winter", dsl.fetchValue(CUSTOMER.NAME, CUSTOMER.ID.eq(saved.getCustomerId())));
    }

    /** The input shows a missing phone number as empty text, and its creation time without microseconds. */
    @Test
    void renamingACustomerChangesNothingElse() {
        var createdAt = LocalDateTime.of(2026, 12, 29, 23, 29, 38, 639_748_000);
        int id = dsl.insertInto(CUSTOMER)
                .set(CUSTOMER.COMPANY_ID, Staff.HARBOR).set(CUSTOMER.NAME, "Aaa Scott").set(CUSTOMER.EMAIL, "aaa.scott@example.com")
                .set(CUSTOMER.CREATED_AT, createdAt).returning(CUSTOMER.ID).fetchSingle().getId();
        signIn("manager@example.com");
        navigateTo("customers/" + id);
        page.getByLabel("Name").first().fill("Aaa Scotts");
        page.getByLabel("Name").first().blur();
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();
        page.waitForCondition(() -> "Aaa Scotts".equals(dsl.fetchValue(CUSTOMER.NAME, CUSTOMER.ID.eq(id))));

        var saved = dsl.fetchSingle(CUSTOMER, CUSTOMER.ID.eq(id));
        assertNull(saved.getPhone());
        assertNull(saved.getNotes());
        assertEquals(createdAt, saved.getCreatedAt());
        var changes = dsl.fetchValue(CHANGE_LOG.CHANGES, CHANGE_LOG.TABLE_NAME.eq("customers").and(CHANGE_LOG.RECORD_ID.eq(String.valueOf(id))));
        assertEquals(Set.of("name"), RecordHistory.changes(changes).keySet());
    }

    @Test
    void theListsInsideOfFormsOpenTheirRecords() {
        openAppointment();
        int customer = dsl.insertInto(CUSTOMER).set(CUSTOMER.COMPANY_ID, Staff.HARBOR).set(CUSTOMER.NAME, "List Guest")
                .returning(CUSTOMER.ID).fetchSingle(CUSTOMER.ID);
        int room = dsl.select(ROOM.ID).from(ROOM).where(ROOM.COMPANY_ID.eq(Staff.HARBOR)).limit(1).fetchSingle(ROOM.ID);
        int person = dsl.select(PERSON.ID).from(PERSON).join(PERSON_APPOINTMENT_TYPE).on(PERSON_APPOINTMENT_TYPE.PERSON_ID.eq(PERSON.ID))
                .where(PERSON.COMPANY_ID.eq(Staff.HARBOR)).limit(1).fetchSingle(PERSON.ID);
        dsl.update(APPOINTMENT).set(APPOINTMENT.CUSTOMER_ID, customer).set(APPOINTMENT.ROOM_ID, room).where(APPOINTMENT.ID.eq(appointment)).execute();
        Locator dialog = page.locator("vaadin-dialog[opened]");
        signIn("manager@example.com");
        for (String form : List.of("customers/" + customer, "resource-view/" + room, "persons/" + person)) {
            navigateTo(form);
            page.locator(".vortex-collection-primary").first().click();
            assertThat(dialog).hasCount(1);
            page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/list-" + form.split("/")[0] + ".png")));
            page.keyboard().press("Escape");
            assertThat(dialog).hasCount(0);
        }
    }

    @Test
    void theSearchDescribesItsResults() {
        openAppointment();
        dsl.insertInto(CUSTOMER).set(CUSTOMER.COMPANY_ID, Staff.HARBOR).set(CUSTOMER.NAME, "Panel Guest").set(CUSTOMER.EMAIL, "panel.guest@example.com").execute();
        navigateTo("customers");
        page.locator("vaadin-button.vortex-global-search").click();
        Locator input = page.locator(".vortex-global-search-input input");
        Locator results = page.locator(".vortex-search-result");
        input.fill("Pa");
        assertThat(page.getByText("Type at least 3 characters.")).isVisible();
        assertThat(results).hasCount(0);
        input.fill("Panel");
        assertThat(results).hasCount(2);
        assertThat(results.first()).containsText("panel.guest@example.com");
        assertThat(results.last().locator(".vortex-search-result-title")).hasText("Panel Guest");
        assertThat(page.locator(".vortex-search-group")).hasText(new String[]{"Customers", "Appointments"});
        assertThat(results.last()).containsText("Confirmed");
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/search.png")));
        page.setViewportSize(390, 800);
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/search-phone.png")));
        page.setViewportSize(1440, 960);
        results.last().click();
        page.waitForURL(url -> url.endsWith("appointments/" + appointment));
        assertThat(page.getByLabel("Customer").first()).isVisible();
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/search-opened.png")));
    }

    private void openAppointment() {
        Staff.clearCalendars(dsl);
        var start = LocalDate.now().atTime(9, 0);
        int service = dsl.select(APPOINTMENT_TYPE.ID).from(APPOINTMENT_TYPE).where(APPOINTMENT_TYPE.COMPANY_ID.eq(Staff.HARBOR)).limit(1).fetchSingle().value1();
        appointment = dsl.insertInto(APPOINTMENT)
                .set(APPOINTMENT.COMPANY_ID, Staff.HARBOR).set(APPOINTMENT.APPOINTMENT_TYPE_ID, service).set(APPOINTMENT.STATUS, "CONFIRMED")
                .set(APPOINTMENT.START_TIME, start).set(APPOINTMENT.END_TIME, start.plusHours(1))
                .set(APPOINTMENT.CUSTOMER_NAME, "Panel Guest")
                .returning(APPOINTMENT.ID).fetchSingle().getId();
        signIn("staff1@example.com");
        navigateTo("appointments");
        page.getByText("Panel Guest").first().click();
    }

    private void signIn(String email) {
        page.setViewportSize(1400, 900);
        page.context().clearCookies();
        page.navigate("http://127.0.0.1:" + port + "/login");
        page.locator("input[name=username]").fill(email);
        page.locator("input[name=password]").fill("password");
        page.locator("input[name=password]").press("Enter");
        page.waitForURL(url -> !url.endsWith("/login"));
    }
}
