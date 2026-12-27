package com.github.appreciated.vortex_crud.demo.resourceplanner;

import com.github.appreciated.vortex_crud.ui_test_base.ReadmeScreenshots;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:sqlite:file:rp_demo_ss?mode=memory&cache=shared",
                "vaadin.productionMode=true"
        }
)
@EnabledIfSystemProperty(named = "captureScreenshots", matches = "true")
class ReadmeScreenshotCaptureTest extends ReadmeScreenshots {
    @Test
    void captureBooking() {
        capture("booking?service=1", "screenshot-booking.png", "vaadin-button:has-text('09:00')", false);
    }

    @Test
    void captureCalendarScreenshot() {
        capture("appointments", "screenshot-calendar-view.png", ".calendar-period:not(:empty)", true);
    }

    @Test
    void captureLoadDashboard() {
        capture("load", "screenshot-slotwell-dashboard.png", "demo-vega-chart svg.marks", true);
    }
}
