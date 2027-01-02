package com.github.appreciated.vortex_forge.demo.resourceplanner;

import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ContextConfiguration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.INVITATION;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ContextConfiguration(initializers = OwnDatabase.class)
class SettingsPageTest extends BaseUITest {

    @LocalServerPort
    private int port;

    @Autowired
    private DSLContext dsl;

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
    void adminsInviteOthersAndSwitchBetweenTheirCompanies() {
        openSettings("max@mustermann.de", 4);
        page.locator(".vortex-setting--link").filter(new Locator.FilterOptions().setHasText("Invitations")).click();
        assertThat(page.locator("h1.vortex-route-title")).hasText("Invitations");
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/settings-invitations.png")));
        Locator company = page.locator(".slotwell-company");
        assertThat(company).containsText("Harbor");
        company.click();
        page.locator("vaadin-select-item").filter(new Locator.FilterOptions().setHasText("Lindenhof")).click();
        assertThat(company).containsText("Lindenhof");
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/company-switched.png")));
        navigateTo("settings");
        // There they only are a manager
        assertThat(page.locator(".vortex-settings-card")).hasCount(3);
    }

    @Test
    void unknownAndForbiddenPagesShowNotFound() {
        openSettings("manager@example.com");
        page.navigate("http://127.0.0.1:" + port + "/does-not-exist");
        assertThat(page.locator(".vortex-page-not-found")).isVisible();
        assertThat(page.locator(".vortex-page-not-found h2")).hasText("Page not found");
        assertThat(page.locator(".vortex-page-not-found vaadin-button")).isVisible();

        page.navigate("http://127.0.0.1:" + port + "/settings/members");
        assertThat(page.locator(".vortex-page-not-found")).isVisible();
        assertThat(page.locator(".vortex-page-not-found h2")).hasText("Page not found");
        page.locator(".vortex-page-not-found vaadin-button").click();
        page.waitForURL("**/load");
    }

    @Test
    void invitedColleagueCreatesAccountOnPhoneAndCannotReuseLink() throws Exception {
        String token = "phone-invitation";
        String email = "yuna@lindenhof.example";
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        dsl.insertInto(INVITATION)
                .set(INVITATION.COMPANY_ID, Staff.LINDENHOF)
                .set(INVITATION.EMAIL, email)
                .set(INVITATION.ROLE, "staff")
                .set(INVITATION.TOKEN_HASH, hash)
                .set(INVITATION.CREATED_AT, LocalDateTime.now())
                .set(INVITATION.EXPIRES_AT, LocalDateTime.now().plusDays(7))
                .execute();

        page.setViewportSize(390, 844);
        page.context().clearCookies();
        page.navigate("http://127.0.0.1:" + port + "/invitation?token=" + token);
        assertThat(page.locator("h1")).hasText("Invitation");
        boolean fitsPhone = (Boolean) page.evaluate("() => document.documentElement.scrollWidth <= window.innerWidth");
        assertTrue(fitsPhone, "Invitation page should not scroll sideways on a phone");

        page.locator("vaadin-password-field input").fill("a-long-password");
        waitForButton("Create account").click();
        assertThat(page.locator("h1")).containsText("Lindenhof");

        // Opening the same link again says it is no longer valid
        page.navigate("http://127.0.0.1:" + port + "/invitation?token=" + token);
        assertThat(page.locator("h1")).hasText("This invitation is no longer valid");

        // The new account can sign in
        page.navigate("http://127.0.0.1:" + port + "/login");
        page.locator("input[name=username]").fill(email);
        page.locator("input[name=password]").fill("a-long-password");
        page.locator("input[name=password]").press("Enter");
        page.waitForURL(url -> !url.endsWith("/login"));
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
        openSettings(user, 3);
    }

    private void openSettings(String user, int sections) {
        page.setViewportSize(1300, 1100);
        page.context().clearCookies();
        page.navigate("http://127.0.0.1:" + port + "/login");
        page.locator("input[name=username]").fill(user);
        page.locator("input[name=password]").fill("password");
        page.locator("input[name=password]").press("Enter");
        page.waitForURL(url -> !url.endsWith("/login"));
        navigateTo("settings");
        assertThat(page.locator(".vortex-settings-card")).hasCount(sections);
    }
}
