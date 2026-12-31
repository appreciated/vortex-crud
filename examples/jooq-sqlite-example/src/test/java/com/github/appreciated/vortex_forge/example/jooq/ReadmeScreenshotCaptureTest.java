package com.github.appreciated.vortex_forge.example.jooq;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.ColorScheme;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:sqlite:file:jooq_example_ss?mode=memory&cache=shared",
                "vaadin.productionMode=true"
        }
)
@EnabledIfSystemProperty(named = "captureScreenshots", matches = "true")
class ReadmeScreenshotCaptureTest {

    @LocalServerPort
    private int port;

    @Test
    void captureCoreViewScreenshots() {
        Path imgDir = Path.of("").toAbsolutePath().getParent().getParent().resolve("img");
        Map<String, String> routesToFiles = new LinkedHashMap<>();
        routesToFiles.put("projects-cards", "screenshot-card-view.png");
        routesToFiles.put("open-tasks", "screenshot-kanban-view.png");
        routesToFiles.put("done-tasks/1", "screenshot-master-detail-view.png");
        routesToFiles.put("submenu", "screenshot-subroute-view.png");

        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true))) {
            BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                    .setViewportSize(1280, 720)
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
                page.waitForTimeout(1500);
                page.screenshot(new Page.ScreenshotOptions().setPath(imgDir.resolve(entry.getValue())));
            }
        }
    }

    @Test
    void captureProjectForm() {
        Path imgDir = Path.of("../../img").toAbsolutePath().normalize();
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true))) {
            Page page = browser.newPage(new Browser.NewPageOptions().setViewportSize(1440, 960).setLocale("en-US"));
            String base = "http://localhost:" + port + "/";
            page.navigate(base + "login");
            page.locator("input[name=username]").fill("max@mustermann.de");
            page.locator("input[name=password]").fill("password");
            page.locator("input[name=password]").press("Enter");
            page.waitForSelector("vaadin-app-layout");
            page.navigate(base + "projects-list");
            var name = page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Filter Name"));
            var description = page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Filter Description"));
            name.fill("Alpha");
            assertThat(page.locator("vaadin-grid-cell-content").getByText("Project Alpha", new Locator.GetByTextOptions().setExact(true))).isVisible();
            description.fill("no matching description");
            assertThat(page.locator("vaadin-grid-cell-content").getByText("Project Alpha", new Locator.GetByTextOptions().setExact(true))).isHidden();
            description.fill("high-priority");
            assertThat(page.locator("vaadin-grid-cell-content").getByText("Project Alpha", new Locator.GetByTextOptions().setExact(true))).isVisible();
            name.fill("");
            description.fill("");
            assertThat(page.locator("vaadin-grid-cell-content").getByText("Project Beta", new Locator.GetByTextOptions().setExact(true))).isVisible();
            description.blur();
            page.waitForLoadState(LoadState.NETWORKIDLE);
            page.screenshot(new Page.ScreenshotOptions().setPath(imgDir.resolve("screenshot-grid-view.png")));

            page.navigate(base + "tasks-list");
            page.locator("vaadin-button").filter(new Locator.FilterOptions().setHasText("Filter")).first().click();
            page.locator("vaadin-popover vaadin-button").filter(new Locator.FilterOptions().setHasText("Status")).click();
            page.locator("vaadin-popover vaadin-checkbox").filter(new Locator.FilterOptions().setHasText("In progress")).click();
            assertThat(page.getByText("Results: ")).isVisible();
            page.waitForTimeout(800);
            page.screenshot(new Page.ScreenshotOptions().setPath(imgDir.resolve("screenshot-filter-view.png")));

            page.navigate(base + "projects-list/1");
            var iframe = page.locator(".tox-edit-area iframe");
            assertThat(iframe).isVisible();
            var editor = page.locator("vaadin-huge-rte");
            assertTrue(editor.boundingBox().height < 400, "Editor should leave room for the rest of the form");
            var input = page.locator("vaadin-text-field").filter(new Locator.FilterOptions()
                    .setHas(page.getByText("Name", new Page.GetByTextOptions().setExact(true)))).first();
            var inputRadius = input.locator("[part='input-field']").evaluate("field => getComputedStyle(field).borderRadius");
            var editorOutline = editor.locator("[part='input-field']");
            assertEquals(inputRadius, editorOutline.evaluate("outline => getComputedStyle(outline).borderRadius"));
            var hostBox = editor.boundingBox();
            var outlineBox = editorOutline.boundingBox();
            assertTrue(outlineBox.y + outlineBox.height <= hostBox.y + hostBox.height + 1,
                    "Editor outline should fit inside vaadin-huge-rte without overflowing the bottom border");
            var inputBg = input.locator("[part='input-field']").evaluate("field => getComputedStyle(field).backgroundColor");
            var canvas = page.frameLocator(".tox-edit-area iframe").locator("html");
            assertThat(editorOutline).hasCSS("background-color", String.valueOf(inputBg));
            assertThat(canvas).hasCSS("background-color", "rgba(0, 0, 0, 0)");
            page.waitForLoadState(LoadState.NETWORKIDLE);
            page.screenshot(new Page.ScreenshotOptions().setPath(imgDir.resolve("screenshot-form-view.png")));
            var theme = page.locator("vaadin-button[title='Toggle dark mode']");
            assertThat(canvas).hasCSS("color-scheme", "dark");
            theme.click();
            assertThat(canvas).hasCSS("color-scheme", "light");
            var lightInputBg = input.locator("[part='input-field']").evaluate("field => getComputedStyle(field).backgroundColor");
            assertThat(editorOutline).hasCSS("background-color", String.valueOf(lightInputBg));
            page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/form-light.png")));
        }
    }
}
