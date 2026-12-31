package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.microsoft.playwright.assertions.LocatorAssertions;
import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Base test for Master-Detail views.
 */
public abstract class AbstractMasterDetailTest extends BaseUITest {

    /**
     * @return the path to the Master-Detail view
     */
    protected String getPath() {
        return "tasks";
    }

    protected String getExistingItemName() {
        return "Done Task A";
    }

    protected String getDeletedItemName() {
        return "Done Task B";
    }

    @Test
    void testMasterDetailListingVisible() {
        navigateTo(getPath());
        waitForAnyElementContainingText(getExistingItemName());
    }

    @Test
    void testCreateEntry() {
        navigateTo(getPath());
        waitForAnyElementContainingText("Create").click();
        Locator field = waitForElement("xpath=(//vaadin-text-field)[2]").locator("input");
        field.fill("Created Entry");
        waitForAnyElementContainingText("Save").click();
        waitForUrlToBe(getPath());
        waitForAnyElementContainingText("Created Entry");
    }

    @Test
    void testUpdateEntry() {
        navigateTo(getPath());
        waitForAnyElementContainingText(getExistingItemName()).click();
        waitForUrlToBe(getPath() + "/1");
        Locator field = waitForElement("vaadin-text-field").locator("input");
        field.fill("");
        field.fill("Updated Entry");
        waitForAnyElementContainingText("Save").click();
        waitForAnyElementContainingText("Entry successfully saved");
    }

    @Test
    void testDeleteEntry() {
        navigateTo(getPath());
        waitForAnyElementContainingText(getDeletedItemName()).click();
        waitForUrlToBe(getPath() + "/2");
        waitForAnyElementContainingText("Delete").click();
        confirmDelete();
        waitForUrlToBe(getPath());
        assertThat(page.locator("vaadin-virtual-list").getByRole(AriaRole.HEADING, new Locator.GetByRoleOptions().setName(getDeletedItemName()))).isHidden();
    }

    @Test
    void tabletsShowTheListOrTheOpenedRecord() {
        page.setViewportSize(820, 1180);
        navigateTo(getPath());
        waitForAnyElementContainingText(getExistingItemName()).click();
        waitForUrlToBe(getPath() + "/1");
        assertThat(page.locator("vaadin-virtual-list")).isHidden();

        page.locator(".mobile-back-button").click();
        waitForUrlToBe(getPath());
        assertThat(page.locator("vaadin-virtual-list")).isVisible();
    }

    @Test
    void phonesShowAllButtonsOfTheNavbar() {
        page.setViewportSize(390, 844);
        navigateTo(getPath());
        var buttons = page.locator(".vortex-navbar-actions > vaadin-button:visible");
        assertThat(buttons.first()).isVisible();
        for (Locator button : buttons.all()) {
            assertThat(button).isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
        }
    }
}
