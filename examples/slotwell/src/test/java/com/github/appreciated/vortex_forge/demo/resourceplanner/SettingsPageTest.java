package com.github.appreciated.vortex_forge.demo.resourceplanner;

import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ContextConfiguration;

import java.nio.file.Path;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@ContextConfiguration(initializers = OwnDatabase.class)
class SettingsPageTest extends BaseUITest {

    @LocalServerPort
    private int port;

    @Test
    void managersChangeSettingsInPlace() {
        openSettings("manager@example.com");
        assertThat(page.locator(".vortex-settings-subtitle")).not().containsText("not change");
        Locator saturday = page.getByRole(AriaRole.CHECKBOX, new Page.GetByRoleOptions().setName("Saturday"));
        boolean before = saturday.isChecked();
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/settings-manager.png")));
        saturday.click();
        assertThat(page.locator("vaadin-notification-card")).isVisible();
        page.reload();
        assertThat(saturday).isChecked(new com.microsoft.playwright.assertions.LocatorAssertions.IsCheckedOptions().setChecked(!before));
        page.setViewportSize(420, 1000);
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/settings-phone.png")));
    }

    @Test
    void pagesOfTheSettingsLeadBack() {
        openSettings("manager@example.com");
        for (String title : new String[]{"API Keys", "Email Templates"}) {
            page.locator(".vortex-setting--link").filter(new Locator.FilterOptions().setHasText(title)).click();
            assertThat(page.locator("h1.vortex-route-title")).hasText(title);
            page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/settings-" + title.replace(' ', '-').toLowerCase() + ".png")));
            page.locator(".route-back-button").click();
            waitForUrlToBe("settings");
            assertThat(page.locator(".vortex-settings-card")).hasCount(3);
        }
    }

    @Test
    void staffOnlySeeTheValues() {
        openSettings("staff1@example.com");
        assertThat(page.locator(".vortex-settings-subtitle")).hasText("You can view these settings, but not change them");
        assertThat(page.getByRole(AriaRole.CHECKBOX, new Page.GetByRoleOptions().setName("Monday"))).hasCount(1);
        assertThat(page.locator(".vortex-setting-input:not([readonly])").filter(new Locator.FilterOptions().setHasNot(page.locator("[readonly]")))).hasCount(0);
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/settings-staff.png")));
    }

    private void openSettings(String user) {
        page.setViewportSize(1300, 1100);
        page.context().clearCookies();
        page.navigate("http://127.0.0.1:" + port + "/login");
        page.locator("input[name=username]").fill(user);
        page.locator("input[name=password]").fill("password");
        page.locator("input[name=password]").press("Enter");
        page.waitForURL(url -> !url.endsWith("/login"));
        navigateTo("settings");
        assertThat(page.locator(".vortex-settings-card")).hasCount(3);
    }
}
