package com.github.appreciated.vortex_crud.demo.shopping;

import java.util.Map;
import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.LoadState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.nio.file.Path;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "vaadin.productionMode=true"
})
@EnabledIfSystemProperty(named = "captureScreenshots", matches = "true")
class ReadmeScreenshotCaptureTest {
    @LocalServerPort int port;

    private static void capture(Page page, String name) {
        page.waitForLoadState(LoadState.NETWORKIDLE);
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("../../img/screenshot-ridgeline-" + name + ".png")));
    }

    @Test
    void captureAndPlaceAnOrder() {
        var images = Path.of("../../img").toAbsolutePath().normalize();
        try (var playwright = Playwright.create();
             var browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true))) {
            var page = browser.newPage(new Browser.NewPageOptions().setViewportSize(1440, 960).setLocale("en-US"));
            page.navigate("http://localhost:" + port + "/shop");
            page.waitForSelector(".product-card");
            page.waitForLoadState(LoadState.NETWORKIDLE);
            page.screenshot(new Page.ScreenshotOptions().setPath(images.resolve("screenshot-ridgeline.png")));

            page.getByText("Traverse 32L", new Page.GetByTextOptions().setExact(true)).click();
            page.getByText("Add to cart", new Page.GetByTextOptions().setExact(true)).click();
            assertThat(page.locator(".cart-count")).hasText("1");
            page.locator("a[href=cart]").click();
            page.locator("a[href=checkout]").click();
            page.waitForSelector(".stepper-progress");
            page.locator("vaadin-select").click();
            page.getByText("Central station", new Page.GetByTextOptions().setExact(true)).click();
            page.getByText("Continue", new Page.GetByTextOptions().setExact(true)).click();
            page.getByText("Continue", new Page.GetByTextOptions().setExact(true)).click();
            assertThat(page.locator(".stepper-feedback")).hasText("Choose a pickup window.");
            page.locator("vaadin-select:visible").click();
            page.getByText("09:00–12:00", new Page.GetByTextOptions().setExact(true)).click();
            page.getByText("Continue", new Page.GetByTextOptions().setExact(true)).click();
            page.getByLabel("Name").fill("Robin Hill");
            page.getByLabel("Email").fill("robin@example.org");
            page.getByText("Continue", new Page.GetByTextOptions().setExact(true)).click();
            page.getByText("Continue", new Page.GetByTextOptions().setExact(true)).click();
            assertThat(page.locator("[aria-current=step]")).containsText("Review");
            page.waitForLoadState(LoadState.NETWORKIDLE);
            page.screenshot(new Page.ScreenshotOptions().setPath(images.resolve("screenshot-ridgeline-checkout.png")));
            page.getByText("Place demo order", new Page.GetByTextOptions().setExact(true)).click();
            assertThat(page.locator(".receipt h2")).hasText("Order placed");

            page.navigate("http://localhost:" + port + "/product?id=3");
            page.waitForSelector("vaadin-button:has-text('Add to cart')");
            capture(page, "product");
            page.navigate("http://localhost:" + port + "/login");
            page.locator("input[name=username]").fill("max@mustermann.de");
            page.locator("input[name=password]").fill("password");
            page.locator("input[name=password]").press("Enter");
            page.waitForURL(address -> !address.contains("login"));
            for (var staffPage : Map.of("staff", "Robin Hill", "products/1", "Options and stock", "low-stock", "Meadow 2P Tent").entrySet()) {
                page.navigate("http://localhost:" + port + "/" + staffPage.getKey());
                page.getByText(staffPage.getValue()).first().waitFor();
                capture(page, staffPage.getKey().replace("/1", ""));
            }
        }
    }
}
