package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.microsoft.playwright.Locator;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Simple tests for a slide-in form dialog that uses a {@code CardFactory}.
 */
public abstract class AbstractFormSlideTest extends BaseUITest {

    /**
     * Path to the slide-in form demo.
     *
     * @return the URL path used for the test
     */
    protected String getPath() {
        return "images";
    }

    @Test
    void testListingVisible() {
        navigateTo(getPath());
        waitForAnyElementContainingText("Red");
    }

    @Test
    void testRequiredFieldValidation() {
        navigateTo(getPath());
        waitForButton("Create").click();

        // Attempt to save without filling required fields
        waitForButton("Save").click();

        Locator errorMessage = waitForAnyElementContainingText("Entry could not be saved");
        assertThat(errorMessage).isVisible();

        // Fill required title field and save
        Locator titleField = waitForElement("//vaadin-dialog//vaadin-text-field").locator("input");
        titleField.fill("New Image");

        waitForButton("Save").click();

        waitForUrlToBe(getPath());
        waitForAnyElementContainingText("New Image");
    }

    @Test
    void testDockedSideFormOnDesktopAndDialogOnMobile() {
        page.setViewportSize(1280, 800);
        navigateTo("images-docked");
        waitForAnyElementContainingText("Red");

        waitForButton("Create").click();

        Locator dock = page.locator("aside.vortex-right-dock");
        assertThat(dock).isVisible();
        assertThat(page.locator("body.vortex-right-dock-open")).isVisible();
        // The buttons in the header stay reachable beside the dock
        page.locator(".vortex-navbar-actions vaadin-button").last().click(new Locator.ClickOptions().setTrial(true));

        dock.locator("vaadin-text-field input").fill("Docked Image");
        dock.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Save")).click();

        assertThat(dock).isHidden();
        waitForAnyElementContainingText("Docked Image");

        // The reason for a rejected save is shown inside the form
        waitForButton("Create").click();
        dock.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Save")).click();
        assertThat(dock.getByRole(com.microsoft.playwright.options.AriaRole.ALERT)).containsText("Entry could not be saved");
        dock.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Cancel").setExact(true)).last().click();
        assertThat(dock).isHidden();

        // A dock that no longer fits becomes a dialog and keeps the input
        waitForButton("Create").click();
        dock.locator("vaadin-text-field input").fill("Unsaved");
        page.setViewportSize(1100, 800);
        assertThat(page.locator("vaadin-dialog[opened] vaadin-text-field input")).hasValue("Unsaved");
        assertThat(dock).isHidden();
        waitForButton("Cancel").click();
        assertThat(page.locator("vaadin-dialog[opened]")).hasCount(0);

        // On mobile viewport, the same docked factory falls back to a modal Vaadin Dialog
        page.setViewportSize(480, 800);
        waitForButton("Create").click();

        Locator dialogField = page.locator("vaadin-dialog[opened] vaadin-text-field input");
        assertThat(dialogField).isVisible();
        assertThat(dock).isHidden();

        dialogField.fill("Mobile Dialog Image");
        waitForButton("Save").click();
        waitForAnyElementContainingText("Mobile Dialog Image");
    }

    @Test
    void testFormContextualColumnLayoutAndSave() {
        page.setViewportSize(1280, 800);
        navigateTo("images-context");
        waitForAnyElementContainingText("Red").click();

        Locator mainCol = page.locator(".vortex-form-main-column");
        Locator contextCol = page.locator("aside.vortex-form-context-column");
        assertThat(mainCol).isVisible();
        assertThat(contextCol).isVisible();

        var mainBox = mainCol.boundingBox();
        var contextBox = contextCol.boundingBox();
        org.junit.jupiter.api.Assertions.assertTrue(
                contextBox.x >= mainBox.x + mainBox.width - 5,
                "Expected contextual column to sit to the right of the main column on desktop");

        mainCol.locator("vaadin-text-field input").fill("Updated Red");
        waitForButton("Save").click();
        waitForUrlToBe("images-context");
        waitForAnyElementContainingText("Updated Red");
    }
}
