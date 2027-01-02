package com.github.appreciated.vortex_forge.demo.resourceplanner;

import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.github.appreciated.vortex_forge.ui_test_base.ReadmeScreenshots;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.INVITATION;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "vaadin.productionMode=true"
        }
)
@EnabledIfSystemProperty(named = "captureScreenshots", matches = "true")
class ReadmeScreenshotCaptureTest extends ReadmeScreenshots {
    @Autowired
    private DSLContext dsl;

    @Test
    void captureInvitation() throws Exception {
        String token = "demo-invitation";
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        dsl.insertInto(INVITATION)
                .set(INVITATION.COMPANY_ID, Staff.HARBOR)
                .set(INVITATION.EMAIL, "nina.berger@harbor.example")
                .set(INVITATION.ROLE, "staff")
                .set(INVITATION.TOKEN_HASH, hash)
                .set(INVITATION.CREATED_AT, LocalDateTime.now())
                .set(INVITATION.EXPIRES_AT, LocalDateTime.now().plusDays(7))
                .execute();
        capture("invitation?token=" + token, "screenshot-slotwell-invitation.png", "vaadin-button", false);
    }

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
