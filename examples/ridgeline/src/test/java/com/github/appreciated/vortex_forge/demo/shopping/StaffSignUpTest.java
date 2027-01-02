package com.github.appreciated.vortex_forge.demo.shopping;

import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ContextConfiguration;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@ContextConfiguration(initializers = OwnDatabase.class)
class StaffSignUpTest extends BaseUITest {

    @LocalServerPort
    private int port;

    @Test
    void newStaffWaitForApprovalBeforeSigningIn() {
        String email = "new-colleague@ridgeline.example";
        String password = "secret-password";

        navigateTo("login");
        waitForButton("Sign up").click();
        page.waitForURL("**/sign-up");
        page.locator("vaadin-email-field input").fill(email);
        page.locator("vaadin-password-field input").fill(password);
        waitForButton("Sign up").click();
        page.waitForURL("**/login");
        assertThat(page.locator("vaadin-notification-card").last()).containsText("approved");

        // Unapproved accounts cannot sign in or reach staff pages
        signIn(email, password);
        assertThat(page.locator("vaadin-notification-card").last()).containsText("approved");
        assertThat(page).hasURL(java.util.regex.Pattern.compile(".*/login$"));
        page.navigate("http://127.0.0.1:" + port + "/staff");
        page.waitForURL("**/login");

        // Existing staff approve the account
        signIn("max@mustermann.de", "password");
        page.waitForURL(url -> !url.endsWith("/login"));
        navigateTo("accounts");
        page.getByText(email, new Page.GetByTextOptions().setExact(true)).click();
        page.waitForURL("**/accounts/*");
        page.locator("button.vortex-switch").click();
        waitForButton("Save").click();
        page.waitForURL("**/accounts");

        // Approved colleagues can sign in and open the staff board
        page.context().clearCookies();
        navigateTo("login");
        signIn(email, password);
        page.waitForURL(url -> !url.endsWith("/login"));
        navigateTo("staff");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Orders to prepare"))).isVisible();
    }

    private void signIn(String username, String password) {
        page.locator("input[name=username]").fill(username);
        page.locator("input[name=password]").fill(password);
        page.locator("input[name=password]").press("Enter");
    }
}
