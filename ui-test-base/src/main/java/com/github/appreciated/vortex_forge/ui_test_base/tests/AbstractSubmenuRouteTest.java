package com.github.appreciated.vortex_forge.ui_test_base.tests;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import com.github.appreciated.vortex_forge.test.BaseUITest;
import org.junit.jupiter.api.Test;

/**
 * Base test for SubmenuRoute navigation.
 */
public abstract class AbstractSubmenuRouteTest extends BaseUITest {

    protected String getParentPath() {
        return "tasks";
    }

    protected String getChildLabel() {
        return "Open";
    }

    protected String getChildPath() {
        return "tasks/open";
    }

    @Test
    void testSubrouteNavigation() {
        navigateTo(getParentPath());
        waitForAnyElementContainingText(getChildLabel()).click();
        waitForUrlToBe(getChildPath());
    }

    @Test
    void recordsOfAListInASubmenuOpenNextToTheMenu() {
        navigateTo("tasks/all");
        page.locator("vaadin-grid-cell-content").getByText("Subroute Task A").first().click();
        waitForUrlToBe("tasks/all/1");
        page.locator("vaadin-form-layout vaadin-text-field").first().waitFor();
        waitForAnyElementContainingText(getChildLabel()).first().waitFor();
    }

    @Test
    void phonesShowTheMenuOrTheOpenedRoute() {
        page.setViewportSize(390, 844);
        navigateTo(getParentPath());
        assertThat(page.locator(".vortex-empty-state")).isHidden();
        waitForAnyElementContainingText(getChildLabel()).first().click();
        waitForUrlToBe(getChildPath());
        assertThat(page.locator("vaadin-card.master").first()).isHidden();

        page.locator(".vortex-submenu-back").click();
        waitForUrlToBe(getParentPath());
        assertThat(page.locator("vaadin-card.master").first()).isVisible();
    }
}
