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
    void managersSaveAllSettingsTogether() {
        openSettings("manager@example.com");
        assertThat(page.locator(".vortex-settings-subtitle")).hasCount(0);
        Locator saturday = page.getByRole(AriaRole.CHECKBOX, new Page.GetByRoleOptions().setName("Saturday"));
        boolean before = saturday.isChecked();
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/settings-manager.png")));
        Locator unsaved = page.locator(".vortex-unsaved-badge");
        assertThat(unsaved).isHidden();
        saturday.click();
        assertThat(unsaved).isVisible();
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/settings-unsaved.png")));
        page.locator(".vortex-setting--link").first().click();
        page.getByText("Stay").click();
        waitForButton("Save").click();
        assertThat(unsaved).isHidden();
        page.reload();
        assertThat(saturday).isChecked(new com.microsoft.playwright.assertions.LocatorAssertions.IsCheckedOptions().setChecked(!before));
        page.setViewportSize(420, 1000);
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/settings-phone.png")));
    }

    @Test
    void rejectedSettingsMarkTheInput() {
        openSettings("manager@example.com");
        setTime("Opens at", "10:00 AM");
        setTime("Closes at", "9:00 AM");
        waitForButton("Save").click();
        assertThat(page.locator("vaadin-time-picker[invalid]")).hasCount(1);
        assertThat(page.locator(".vortex-unsaved-badge")).isVisible();
        page.locator(".vortex-setting--link").first().click();
        page.getByText("Leave", new Page.GetByTextOptions().setExact(true)).click();
        assertThat(page.locator("h1.vortex-route-title")).hasText("Email Templates");
    }

    private void setTime(String setting, String time) {
        Locator input = page.locator(".vortex-setting").filter(new Locator.FilterOptions().setHasText(setting)).locator("input");
        input.fill(time);
        input.press("Enter");
        input.blur();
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
