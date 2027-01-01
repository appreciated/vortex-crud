package com.github.appreciated.vortex_forge.ui_test_base;

import java.util.function.Consumer;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.LoadState;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.nio.file.Path;

/** Capture documentation against an isolated, seeded application on a random port. */
public abstract class ReadmeScreenshots {
    @LocalServerPort
    private int port;

    /** Who signs in for the pages of the staff. */
    protected String account = "max@mustermann.de";

    protected void capture(String route, String file, String readySelector, boolean staff) {
        capture(route, file, readySelector, staff, page -> {});
    }

    /** @param prepare what to do on the page before the picture is taken */
    protected void capture(String route, String file, String readySelector, boolean staff, Consumer<Page> prepare) {
        Path imgDir = Path.of("").toAbsolutePath().getParent().getParent().resolve("img");
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true))) {
            BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                    .setViewportSize(1440, 960)
                    .setLocale("en-US"));
            Page page = context.newPage();
            String base = "http://localhost:" + port + "/";
            if (staff) {
                page.navigate(base + "login");
                page.waitForSelector("vaadin-app-layout, vaadin-login-form");
                if (page.locator("vaadin-login-form").isVisible()) {
                    page.locator("input[name=username]").fill(account);
                    page.locator("input[name=password]").fill("password");
                    page.locator("input[name=password]").press("Enter");
                    page.waitForSelector("vaadin-app-layout");
                }
                page.waitForLoadState(LoadState.NETWORKIDLE);
            }
            page.navigate(base + route);
            page.waitForSelector(readySelector);
            prepare.accept(page);
            page.waitForLoadState(LoadState.NETWORKIDLE);
            page.screenshot(new Page.ScreenshotOptions().setPath(imgDir.resolve(file)));
        }
    }
}
