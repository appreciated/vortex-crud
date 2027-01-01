package com.github.appreciated.vortex_forge.demo.devplatform;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.github.appreciated.vortex_forge.ui_test_base.ReadmeScreenshots;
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
        capture("repositories/1", "screenshot-dev-repository.png", ".repo-readme-card", true);
        capture("repositories/1/releases", "screenshot-dev-releases.png", "vaadin-grid-cell-content:has-text('Initial Stable Release')", true);
    }

    @Test
    void captureCollaboration() {
        capture("repositories/1/pull-requests", "screenshot-mergeyard-pull-request.png", "vaadin-grid-cell-content:has-text('Greet people by name')", true, page -> {
            page.locator("vaadin-grid-cell-content:has-text('Greet people by name')").click();
            page.waitForSelector("vaadin-button:has-text('Merge pull request')");
        });
        capture("repositories/1/issues/2", "screenshot-mergeyard-issue.png", "h4:has-text('Comments')", true);
        capture("repositories/1/settings", "screenshot-settings-view.png", "h3:has-text('General')", true);
        capture("pipelines/1", "screenshot-mergeyard-pipeline.png", "vaadin-button:has-text('Run pipeline')", true);
    }

    @Test
    void captureNotifications() {
        capture("notifications", "screenshot-mergeyard-notifications.png", ".vortex-notifications vaadin-message", true);
    }

    @Test
    void captureDashboard() {
        capture("dashboard", "screenshot-mergeyard-dashboard.png", "demo-vega-chart svg.marks", true);
    }
}
