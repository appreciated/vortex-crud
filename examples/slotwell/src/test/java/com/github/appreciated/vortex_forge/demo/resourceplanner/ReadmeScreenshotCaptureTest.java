package com.github.appreciated.vortex_forge.demo.resourceplanner;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.github.appreciated.vortex_forge.ui_test_base.ReadmeScreenshots;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "vaadin.productionMode=true"
        }
)
@EnabledIfSystemProperty(named = "captureScreenshots", matches = "true")
class ReadmeScreenshotCaptureTest extends ReadmeScreenshots {
    @Test
    void captureBooking() {
        capture("harbor/booking?service=1", "screenshot-booking.png", ".booking-day vaadin-button", false);
    }

    @Test
    void captureCalendarScreenshot() {
        // Is a specialist, so the filter for their own appointments is shown
        account = "manager@example.com";
        capture("appointments", "screenshot-calendar-view.png", ".calendar-period:not(:empty)", true);
    }

    @Test
    void captureCalendarEntryFormScreenshot() {
        account = "manager@example.com";
        capture("appointments", "screenshot-slotwell-appointment-form.png", ".fc-event", true, page -> {
            page.locator(".fc-event").first().click();
            page.locator("aside.vortex-right-dock").waitFor();
            page.waitForTimeout(300);
        });
    }

    @Test
    void captureSearch() {
        account = "manager@example.com";
        capture("customers", "screenshot-search.png", "vaadin-button.vortex-global-search", true, page -> {
            page.locator("vaadin-button.vortex-global-search").click();
            page.locator(".vortex-global-search-input input").fill("nora w");
            page.locator(".vortex-search-group").nth(1).waitFor();
            page.waitForTimeout(500);
        });
    }

    @Test
    void captureNotifications() {
        account = "manager@example.com";
        capture("notifications", "screenshot-slotwell-notifications.png", ".vortex-notifications vaadin-message", true);
        capture("load", "screenshot-notifications.png", "demo-vega-chart svg.marks", true, page -> {
            page.getByLabel("Notifications").click();
            page.locator("vaadin-popover vaadin-message").first().waitFor();
            page.waitForTimeout(500);
        });
    }

    @Test
    void captureStaffPages() {
        capture("persons/1", "screenshot-slotwell-person.png", "h4:has-text('Services')", true);
        capture("email-templates/1", "screenshot-slotwell-email-template.png", "vaadin-button:has-text('Save')", true, page -> page.waitForTimeout(1500));
    }

    @Test
    void captureLoadDashboard() {
        capture("load", "screenshot-slotwell-dashboard.png", "demo-vega-chart svg.marks", true);
    }
}
