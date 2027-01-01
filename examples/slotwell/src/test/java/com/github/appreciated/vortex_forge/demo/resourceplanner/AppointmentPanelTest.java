package com.github.appreciated.vortex_forge.demo.resourceplanner;

import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ContextConfiguration;

import java.nio.file.Path;
import java.time.LocalDate;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.APPOINTMENT;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ContextConfiguration(initializers = OwnDatabase.class)
class AppointmentPanelTest extends BaseUITest {

    @LocalServerPort
    private int port;

    @Autowired
    private DSLContext dsl;

    @Test
    void cancellingAnAppointmentIsInTheMenuOfThePanel() {
        Staff.clearCalendars(dsl);
        var start = LocalDate.now().atTime(9, 0);
        dsl.update(APPOINTMENT)
                .set(APPOINTMENT.START_TIME, start).set(APPOINTMENT.END_TIME, start.plusHours(1))
                .set(APPOINTMENT.CUSTOMER_NAME, "Panel Guest").setNull(APPOINTMENT.CUSTOMER_EMAIL).setNull(APPOINTMENT.CUSTOMER_ID)
                .where(APPOINTMENT.ID.eq(1)).execute();
        page.setViewportSize(1400, 900);
        page.navigate("http://127.0.0.1:" + port + "/login");
        page.locator("input[name=username]").fill("max@mustermann.de");
        page.locator("input[name=password]").fill("password");
        page.locator("input[name=password]").press("Enter");
        page.waitForURL(url -> !url.endsWith("/login"));
        navigateTo("appointments");
        page.getByText("Panel Guest").first().click();

        Locator panel = page.locator("aside.vortex-right-dock");
        assertThat(panel).isVisible();
        Locator cancel = page.locator("vaadin-button", new Page.LocatorOptions().setHasText("Cancel appointment"));
        assertThat(cancel).isHidden();
        panel.locator(".vortex-form-menu").click();
        assertThat(cancel).isVisible();
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/appointment-panel.png")));
        cancel.click();
        assertThat(panel).isHidden();
        assertEquals("CANCELLED", dsl.fetchValue(APPOINTMENT.STATUS, APPOINTMENT.ID.eq(1)));
    }
}
