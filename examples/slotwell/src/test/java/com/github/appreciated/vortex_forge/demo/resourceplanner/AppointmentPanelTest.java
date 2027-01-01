package com.github.appreciated.vortex_forge.demo.resourceplanner;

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

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.APPOINTMENT;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.APPOINTMENT_TYPE;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.CUSTOMER;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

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
        assertThat(panel.locator("vaadin-select[readonly]")).hasCount(1);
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

    private void openAppointment() {
        Staff.clearCalendars(dsl);
        var start = LocalDate.now().atTime(9, 0);
        int service = dsl.select(APPOINTMENT_TYPE.ID).from(APPOINTMENT_TYPE).where(APPOINTMENT_TYPE.COMPANY_ID.eq(Staff.HARBOR)).limit(1).fetchSingle().value1();
        appointment = dsl.insertInto(APPOINTMENT)
                .set(APPOINTMENT.COMPANY_ID, Staff.HARBOR).set(APPOINTMENT.APPOINTMENT_TYPE_ID, service).set(APPOINTMENT.STATUS, "CONFIRMED")
                .set(APPOINTMENT.START_TIME, start).set(APPOINTMENT.END_TIME, start.plusHours(1))
                .set(APPOINTMENT.CUSTOMER_NAME, "Panel Guest")
                .returning(APPOINTMENT.ID).fetchSingle().getId();
        page.setViewportSize(1400, 900);
        page.context().clearCookies();
        page.navigate("http://127.0.0.1:" + port + "/login");
        page.locator("input[name=username]").fill("staff1@example.com");
        page.locator("input[name=password]").fill("password");
        page.locator("input[name=password]").press("Enter");
        page.waitForURL(url -> !url.endsWith("/login"));
        navigateTo("appointments");
        page.getByText("Panel Guest").first().click();
    }
}
