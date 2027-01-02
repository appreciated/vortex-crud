package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.microsoft.playwright.Dialog;
import java.util.function.Consumer;
import java.util.List;
import java.util.ArrayList;
import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public abstract class AbstractLifecycleTest extends BaseUITest {

    public String getAdditionalFieldsPath() {
        return "lifecycle-test";
    }

    /**
     * Override this method to provide the expected entity name from test data.
     * Default is "Lifecycle Test Entity".
     */
    protected String getExpectedEntityName() {
        return "Lifecycle Test Entity";
    }

    @Test
    void unknownPagesAreExplained() {
        for (String path : java.util.List.of("does-not-exist", getAdditionalFieldsPath() + "/4711")) {
            navigateTo(path);
            assertThat(page.getByText("Page not found")).isVisible();
        }
    }

    @Test
    void testListingVisible() {
        navigateTo(getAdditionalFieldsPath());
        Locator webElement = page.getByText(getExpectedEntityName(), new Page.GetByTextOptions().setExact(true)).first();
        webElement.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
        String tagName = (String) webElement.evaluate("element => element.tagName.toLowerCase()");
        assertEquals("vaadin-grid-cell-content", tagName);
    }

    @Test
    void testEntityLoading() {
        navigateTo(getAdditionalFieldsPath());
        page.getByText(getExpectedEntityName(), new Page.GetByTextOptions().setExact(true)).first().click();
        waitForUrlToBe(getAdditionalFieldsPath() + "/1");

        // This test only verifies that navigation to detail view works
        // Specific field checks are in their respective tests
        assertThat(page.locator("vaadin-form-layout")).isVisible();
    }

    @Test
    void testCreateEntry() {
        navigateTo(getAdditionalFieldsPath());
        waitForAnyElementContainingText("Create").click();

        Locator nameField = waitForElementContainingText("vaadin-text-field", "Name").locator("input");
        nameField.fill("Created Entity");

        waitForAnyElementContainingText("Save").click();
        waitForUrlToBe(getAdditionalFieldsPath());
        waitForAnyElementContainingText("Created Entity");
    }

    @Test
    void testUpdateEntry() {
        navigateTo(getAdditionalFieldsPath());
        page.getByText(getExpectedEntityName(), new Page.GetByTextOptions().setExact(true)).first().click();
        waitForUrlToBe(getAdditionalFieldsPath() + "/1");

        Locator nameField = waitForElementContainingText("vaadin-text-field", "Name").locator("input");
        nameField.fill("");
        nameField.fill("Updated Entity");

        waitForAnyElementContainingText("Save").click();
        waitForUrlToBe(getAdditionalFieldsPath());
        waitForAnyElementContainingText("Updated Entity");
    }

    @Test
    void testDeleteEntry() {
        navigateTo(getAdditionalFieldsPath());
        page.getByText(getExpectedEntityName(), new Page.GetByTextOptions().setExact(true)).first().click();
        waitForUrlToBe(getAdditionalFieldsPath() + "/1");

        waitForAnyElementContainingText("Delete").click();
        confirmDelete();
        waitForUrlToBe(getAdditionalFieldsPath());

        // Wait for the grid to refresh and the entity to disappear
        waitForTextToDisappear(getExpectedEntityName());
        assertTrue(page.getByText(getExpectedEntityName(), new Page.GetByTextOptions().setExact(true)).all().isEmpty());
    }

    /** The hook of the test application rejects it. */
    @Test
    void testRejectedDeletionTellsWhy() {
        navigateTo(getAdditionalFieldsPath());
        waitForAnyElementContainingText("Create").click();
        waitForElementContainingText("vaadin-text-field", "Name").locator("input").fill("Locked Entity");
        waitForAnyElementContainingText("Save").click();
        waitForAnyElementContainingText("Locked Entity").click();
        waitForUrlToBe(getAdditionalFieldsPath() + "/2");

        waitForButton("Delete").click();
        confirmDelete();
        waitForAnyElementContainingText("This entity is locked");
        waitForUrlToBe(getAdditionalFieldsPath() + "/2");
    }

    @Test
    void testDeleteCanBeCancelledAndUnsavedChangesPromptOnLeave() {
        navigateTo(getAdditionalFieldsPath());
        page.getByText(getExpectedEntityName(), new Page.GetByTextOptions().setExact(true)).first().click();
        waitForUrlToBe(getAdditionalFieldsPath() + "/1");

        // Cancelling delete keeps the record intact
        waitForButton("Delete").click();
        page.locator("vaadin-confirm-dialog vaadin-button[slot='cancel-button']").click();
        waitForUrlToBe(getAdditionalFieldsPath() + "/1");

        // Editing marks the form as unsaved and prompts before leaving
        Locator nameField = waitForElementContainingText("vaadin-text-field", "Name").locator("input");
        nameField.fill("Unsaved Draft");
        nameField.blur();
        assertThat(page.locator(".vortex-unsaved-badge")).isVisible();

        assertEquals(List.of("beforeunload"), dialogsOnReload());
        assertThat(nameField).hasValue(getExpectedEntityName());
        assertEquals(List.of(), dialogsOnReload());

        // The browser also warns while the text is still being typed
        nameField.click();
        nameField.pressSequentially("Typing");
        assertEquals(List.of("beforeunload"), dialogsOnReload());

        nameField.click();
        nameField.pressSequentially("Typing");
        page.evaluate("() => history.back()");
        page.locator("vaadin-confirm-dialog vaadin-button[slot='cancel-button']").click();
        waitForUrlToBe(getAdditionalFieldsPath() + "/1");

        // Who stays can still use the menu and the back button afterwards
        for (int i = 0; i < 2; i++) {
            page.locator("vaadin-side-nav-item").first().click();
            page.locator("vaadin-confirm-dialog vaadin-button[slot='cancel-button']").click();
            assertThat(page.locator("vaadin-confirm-dialog")).hasCount(0);
            waitForUrlToBe(getAdditionalFieldsPath() + "/1");
        }

        nameField.fill("Unsaved Draft");
        nameField.blur();
        assertThat(page.locator(".vortex-unsaved-badge")).isVisible();
        page.locator(".route-back-button").click();
        page.locator("vaadin-confirm-dialog vaadin-button[slot='cancel-button']").click();
        waitForUrlToBe(getAdditionalFieldsPath() + "/1");

        page.locator(".route-back-button").click();
        page.locator("vaadin-confirm-dialog vaadin-button[slot='confirm-button']").click();
        waitForUrlToBe(getAdditionalFieldsPath());
    }

    private List<String> dialogsOnReload() {
        List<String> types = new ArrayList<>();
        Consumer<Dialog> accept = dialog -> {
            types.add(dialog.type());
            dialog.accept();
        };
        page.onDialog(accept);
        page.reload();
        page.offDialog(accept);
        return types;
    }
}
