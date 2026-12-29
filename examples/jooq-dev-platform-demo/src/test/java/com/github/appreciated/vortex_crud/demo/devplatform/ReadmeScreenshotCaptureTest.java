package com.github.appreciated.vortex_crud.demo.devplatform;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.ui_test_base.ReadmeScreenshots;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "vaadin.productionMode=true"
})
@EnabledIfSystemProperty(named = "captureScreenshots", matches = "true")
class ReadmeScreenshotCaptureTest extends ReadmeScreenshots {
    @Test
    void captureDemo() {
        capture("repositories", "screenshot-dev-repositories.png", "vaadin-app-layout", true);
        capture("repositories/1", "screenshot-dev-repository.png", "a[href*='/pipelines']", true);
        capture("repositories/1/releases", "screenshot-dev-releases.png", "vaadin-grid-cell-content:has-text('Initial Stable Release')", true);
    }

    @Test
    void captureDashboard() {
        capture("dashboard", "screenshot-mergeyard-dashboard.png", "demo-vega-chart svg.marks", true);
    }
}
