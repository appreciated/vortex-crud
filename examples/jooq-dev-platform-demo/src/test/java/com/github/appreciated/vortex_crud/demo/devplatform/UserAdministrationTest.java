package com.github.appreciated.vortex_crud.demo.devplatform;

import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.UsersRecord;
import com.github.appreciated.vortex_crud.ui_test_base.BaseUITest;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.USERS;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.USER_API_KEY;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.USER_SSH_KEY;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The demo signs in the administrator Max, who manages Erika (2). */
class UserAdministrationTest extends BaseUITest {

    private static final int ERIKA = 2;

    @LocalServerPort
    private int port;

    @Autowired
    private DSLContext dsl;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @DynamicPropertySource
    static void useOwnDatabase(DynamicPropertyRegistry registry) throws Exception {
        Path database = Files.createTempDirectory("users-test").resolve("test.db");
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + database);
    }

    @BeforeEach
    void openDisabledUser() {
        dsl.deleteFrom(USER_API_KEY).where(USER_API_KEY.USER_ID.eq(ERIKA)).execute();
        dsl.deleteFrom(USER_SSH_KEY).where(USER_SSH_KEY.USER_ID.eq(ERIKA)).execute();
        dsl.insertInto(USER_API_KEY).set(USER_API_KEY.USER_ID, ERIKA).set(USER_API_KEY.TITLE, "Test").set(USER_API_KEY.KEY_HASH, "hash").execute();
        dsl.insertInto(USER_SSH_KEY).set(USER_SSH_KEY.USER_ID, ERIKA).set(USER_SSH_KEY.TITLE, "Test").set(USER_SSH_KEY.PUBLIC_KEY, "key").execute();
        dsl.update(USERS).set(USERS.DISABLED, true).set(USERS.PASSWORD_HASH, "old hash").where(USERS.ID.eq(ERIKA)).execute();
        page.navigate("http://127.0.0.1:" + port + "/login");
        page.waitForURL(url -> !url.endsWith("/login"));
        navigateTo("users/" + ERIKA);
        page.locator("vaadin-password-field").waitFor();
    }

    @Test
    void enablingCanKeepPasswordAndKeys() {
        untickDisabled();
        page.waitForNavigation(() -> clickButton("Enable and keep them"));
        assertThat(page.getByLabel("Disabled")).not().isChecked();

        assertFalse(erika().getDisabled());
        assertEquals("old hash", erika().getPasswordHash());
        assertEquals(2, keysOfErika());
    }

    @Test
    void enablingCanDiscardPasswordAndKeysSoThatTheAdministratorSetsANewPassword() {
        int keysOfOthers = dsl.fetchCount(USER_API_KEY, USER_API_KEY.USER_ID.ne(ERIKA));
        untickDisabled();
        page.waitForNavigation(() -> clickButton("Enable and discard password and keys"));
        assertThat(page.getByLabel("Disabled")).not().isChecked();

        assertFalse(erika().getDisabled());
        assertNull(erika().getPasswordHash());
        assertEquals(0, keysOfErika());
        assertEquals(keysOfOthers, dsl.fetchCount(USER_API_KEY, USER_API_KEY.USER_ID.ne(ERIKA)));

        page.locator("vaadin-password-field input").fill("new password");
        clickButton("Save");
        page.waitForURL(url -> !url.contains("/users/"));
        assertTrue(passwordEncoder.matches("new password", erika().getPasswordHash()));
    }

    @Test
    void cancellingLeavesTheUserDisabled() {
        untickDisabled();
        clickButton("Cancel");
        assertThat(page.getByLabel("Disabled")).isChecked();
        assertTrue(erika().getDisabled());
        assertEquals(2, keysOfErika());
    }

    private void untickDisabled() {
        assertThat(page.getByLabel("Disabled")).isChecked();
        page.getByLabel("Disabled").click();
    }

    private void clickButton(String name) {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name).setExact(true)).click();
    }

    private UsersRecord erika() {
        return dsl.selectFrom(USERS).where(USERS.ID.eq(ERIKA)).fetchSingle();
    }

    private int keysOfErika() {
        return dsl.fetchCount(USER_API_KEY, USER_API_KEY.USER_ID.eq(ERIKA)) + dsl.fetchCount(USER_SSH_KEY, USER_SSH_KEY.USER_ID.eq(ERIKA));
    }
}
