package com.github.appreciated.vortex_crud.demo.projectmanagement;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.ColorScheme;
import com.microsoft.playwright.options.LoadState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:sqlite:file:pm_demo_ss?mode=memory&cache=shared",
                "vaadin.productionMode=true"
        }
)
@EnabledIfSystemProperty(named = "captureScreenshots", matches = "true")
class ReadmeScreenshotCaptureTest {

    @LocalServerPort
    private int port;

    @Test
    void captureProjectManagementScreenshots() {
        Path imgDir = Path.of("").toAbsolutePath().getParent().getParent().resolve("img");
        Map<String, String> routesToFiles = new LinkedHashMap<>();
        routesToFiles.put("shopper-journey", "screenshot-story-map-view.png");
        routesToFiles.put("task-tree", "screenshot-tree-grid-view.png");

        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true))) {
            BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                    .setViewportSize(1440, 960)
                    .setLocale("en-US")
                    .setColorScheme(ColorScheme.LIGHT));
            Page page = context.newPage();

            page.navigate("http://localhost:" + port + "/login");
            page.waitForLoadState(LoadState.NETWORKIDLE);
            page.waitForSelector("vaadin-app-layout", new Page.WaitForSelectorOptions().setTimeout(30_000));
            page.waitForTimeout(1000);

            for (Map.Entry<String, String> entry : routesToFiles.entrySet()) {
                page.navigate("http://localhost:" + port + "/" + entry.getKey());
                page.waitForLoadState(LoadState.NETWORKIDLE);
                page.waitForSelector("vaadin-app-layout", new Page.WaitForSelectorOptions().setTimeout(15_000));
                assertTrue((Boolean) page.locator(".vortex-navbar-title").evaluate(
                        "element => getComputedStyle(element, '::before').backgroundImage.includes('logo.png')"));
                page.waitForTimeout(1500);
                page.screenshot(new Page.ScreenshotOptions().setPath(imgDir.resolve(entry.getValue())));
                if (entry.getKey().equals("shopper-journey")) {
                    var target = page.locator(".story-cell[data-activity='Find gear'][data-slice='Next release']");
                    var story = page.locator(".story-card").filter(new Locator.FilterOptions().setHasText("Search by product name"));
                    story.dragTo(target);
                    assertThat(target).containsText("Search by product name");
                    page.reload();
                    assertThat(target).containsText("Search by product name");
                }
            }
        }
    }
}
