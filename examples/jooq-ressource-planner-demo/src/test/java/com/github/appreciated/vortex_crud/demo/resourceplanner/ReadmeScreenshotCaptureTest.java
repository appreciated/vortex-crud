package com.github.appreciated.vortex_crud.demo.resourceplanner;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.ColorScheme;
import com.microsoft.playwright.options.LoadState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.nio.file.Path;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:sqlite:file:rp_demo_ss?mode=memory&cache=shared",
                "vaadin.productionMode=true"
        }
)
@EnabledIfSystemProperty(named = "captureScreenshots", matches = "true")
class ReadmeScreenshotCaptureTest {

    @LocalServerPort
    private int port;

    @Test
    void captureCalendarScreenshot() {
        Path imgDir = Path.of("").toAbsolutePath().getParent().getParent().resolve("img");

        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true))) {
            BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                    .setViewportSize(1280, 720)
                    .setLocale("en-US")
                    .setColorScheme(ColorScheme.LIGHT));
            Page page = context.newPage();

            page.navigate("http://localhost:" + port + "/login");
            page.waitForLoadState(LoadState.NETWORKIDLE);
            page.waitForSelector("vaadin-app-layout", new Page.WaitForSelectorOptions().setTimeout(30_000));
            page.waitForTimeout(1000);

            page.navigate("http://localhost:" + port + "/appointments");
            page.waitForLoadState(LoadState.NETWORKIDLE);
            page.waitForSelector("vaadin-app-layout", new Page.WaitForSelectorOptions().setTimeout(15_000));
            page.waitForTimeout(2000);
            page.screenshot(new Page.ScreenshotOptions().setPath(imgDir.resolve("screenshot-calendar-view.png")));
        }
    }
}
