package com.github.appreciated.vortex_forge.demo.projectmanagement;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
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
@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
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
        routesToFiles.put("my-tasks", "screenshot-relayboard-tasks.png");
        routesToFiles.put("my-tasks/3", "screenshot-relayboard-task.png");
        routesToFiles.put("projects/2", "screenshot-relayboard-project.png");
        routesToFiles.put("workflow", "screenshot-relayboard-workflow.png");
        routesToFiles.put("custom-fields", "screenshot-relayboard-custom-fields.png");
        routesToFiles.put("notifications", "screenshot-relayboard-notifications.png");

        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true))) {
            BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                    .setViewportSize(1440, 960)
                    .setLocale("en-US")
                    .setColorScheme(ColorScheme.LIGHT));
            Page page = context.newPage();

            page.navigate("http://localhost:" + port + "/login");
            page.locator("input[name=username]").fill("max@mustermann.de");
            page.locator("input[name=password]").fill("password");
            page.locator("input[name=password]").press("Enter");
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

                    var addStory = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add story").setExact(true));
                    assertThat(addStory).hasCount(1);
                    addStory.click();
                    var dialog = page.getByRole(AriaRole.DIALOG);
                    dialog.getByLabel("Title").fill("Check stock near me");
                    dialog.getByLabel("Activity").fill("Find gear");
                    page.locator("vaadin-combo-box-item:visible").getByText("Find gear", new Locator.GetByTextOptions().setExact(true)).click();
                    dialog.getByLabel("Release").fill("Next release");
                    page.locator("vaadin-combo-box-item:visible").getByText("Next release", new Locator.GetByTextOptions().setExact(true)).click();
                    dialog.locator("vaadin-select").click();
                    page.locator("vaadin-select-item:visible").getByText("To Do", new Locator.GetByTextOptions().setExact(true)).click();
                    dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Save").setExact(true)).click();
                    assertThat(target).containsText("Check stock near me");
                }
            }
        }
    }
}
