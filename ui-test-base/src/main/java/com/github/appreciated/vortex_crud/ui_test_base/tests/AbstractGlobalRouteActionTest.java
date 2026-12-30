package com.github.appreciated.vortex_crud.ui_test_base.tests;

import com.github.appreciated.vortex_crud.ui_test_base.BaseUITest;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Base test for global route actions and list power features (multi-select bulk actions,
 * inline grid editing with undo, CSV/JSON export & import, and visual filter builder).
 */
public abstract class AbstractGlobalRouteActionTest extends BaseUITest {

    protected String getPath() {
        return "missing-features-test";
    }

    @Test
    void testGlobalRouteActionVisible() {
        navigateTo(getPath());
        // "Print" button should be visible in the header or toolbar
        waitForAnyElementContainingText("Print");
    }

    @Test
    void testBulkMultiSelectWithConfirmation() {
        navigateTo("list-power-features");
        Locator bulkButton = page.locator("vaadin-button", new com.microsoft.playwright.Page.LocatorOptions().setHasText("Bulk Tag"));
        assertThat(bulkButton).isDisabled();

        // Select first data row checkbox (index 0 is header select-all, index 1 is first row)
        Locator rowCheckbox = page.locator("vaadin-grid vaadin-checkbox").nth(1);
        assertThat(rowCheckbox).isVisible();
        rowCheckbox.click();

        assertThat(bulkButton).isEnabled();
        waitForAnyElementContainingText("1 selected");

        bulkButton.click();
        waitForAnyElementContainingText("Apply bulk update?");
        page.getByRole(AriaRole.BUTTON, new com.microsoft.playwright.Page.GetByRoleOptions().setName("Confirm")).click();

        waitForAnyElementContainingText("[tagged]");
    }

    @Test
    void testInlineGridEditAndUndo() {
        navigateTo("list-power-features");
        Locator cell = page.locator("vaadin-grid-cell-content").filter(new Locator.FilterOptions().setHasText("Test Entity 1")).first();
        assertThat(cell).isVisible();
        String original = cell.innerText().trim();

        cell.dblclick();
        Locator editorInput = page.locator("vaadin-grid vaadin-text-field input").first();
        assertThat(editorInput).isVisible();
        editorInput.fill("Inline Edited");
        editorInput.press("Enter");

        waitForAnyElementContainingText("Inline Edited");

        Locator undoBtn = page.locator("vaadin-button", new com.microsoft.playwright.Page.LocatorOptions().setHasText("Undo"));
        assertThat(undoBtn).isVisible();
        undoBtn.click();

        waitForAnyElementContainingText(original);
    }

    @Test
    void testExportImportAndFilterBuilder() {
        navigateTo("list-power-features");
        assertThat(page.locator("a[download] vaadin-button", new com.microsoft.playwright.Page.LocatorOptions().setHasText("Export CSV"))).isVisible();
        assertThat(page.locator("a[download] vaadin-button", new com.microsoft.playwright.Page.LocatorOptions().setHasText("Export JSON"))).isVisible();

        Locator importBtn = page.locator("vaadin-button", new com.microsoft.playwright.Page.LocatorOptions().setHasText("Import"));
        assertThat(importBtn).isVisible();
        importBtn.click();
        assertThat(page.locator("vaadin-upload")).isVisible();
        page.getByRole(AriaRole.BUTTON, new com.microsoft.playwright.Page.GetByRoleOptions().setName("Cancel")).click();

        Locator valueInput = page.locator("vaadin-text-field input[placeholder='Value']");
        assertThat(valueInput).isVisible();
        valueInput.fill("NoSuchRecordXYZ");
        page.locator("vaadin-button", new com.microsoft.playwright.Page.LocatorOptions().setHasText("Add filter")).click();

        waitForAnyElementContainingText("Name ~ NoSuchRecordXYZ");
        waitForAnyElementContainingText("No items found");

        page.locator("vaadin-button", new com.microsoft.playwright.Page.LocatorOptions().setHasText("Clear filters")).click();
        waitForAnyElementContainingText("Test Entity 1");
    }
}
