package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Base test for global route actions and list power features (multi-select bulk actions,
 * inline grid editing with undo, CSV/JSON export & import, and the filter bar).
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
    void testExportAndImport() {
        navigateTo("list-power-features");
        assertThat(page.locator("a[download] vaadin-button", new com.microsoft.playwright.Page.LocatorOptions().setHasText("Export CSV"))).isVisible();
        assertThat(page.locator("a[download] vaadin-button", new com.microsoft.playwright.Page.LocatorOptions().setHasText("Export JSON"))).isVisible();

        Locator importBtn = page.locator("vaadin-button", new com.microsoft.playwright.Page.LocatorOptions().setHasText("Import"));
        assertThat(importBtn).isVisible();
        importBtn.click();
        assertThat(page.locator("vaadin-upload")).isVisible();
        page.getByRole(AriaRole.BUTTON, new com.microsoft.playwright.Page.GetByRoleOptions().setName("Cancel")).click();
    }

    @Test
    void filtersByValuesWithCountsAndRestoresThemFromTheLink() {
        navigateTo("list-power-features");
        openFilter("Status");
        assertThat(filterValue("Open")).containsText("2");
        // Only the most frequent values show at first
        assertThat(filterValue("Step 8")).isHidden();
        popover().getByText("Show all").click();
        assertThat(filterValue("Step 8")).isVisible();

        filterValue("Open").click();
        assertThat(cell("Open today")).isVisible();
        assertThat(cell("Done today")).isHidden();
        filterValue("Done").click();
        assertThat(cell("Done today")).isVisible();
        assertThat(page.locator(".vortex-filter-results")).hasText("Results: 3");
        page.keyboard().press("Escape");

        // The other field only offers what is left, and both have to match
        openFilter("Due");
        popover().getByText("Today", new Locator.GetByTextOptions().setExact(true)).click();
        assertThat(page.locator(".vortex-filter-results")).hasText("Results: 2");
        assertThat(cell("Open yesterday")).isHidden();

        page.reload();
        assertThat(page.locator(".vortex-filter-chip")).hasCount(2);
        assertThat(chip("Status: Open, Done")).isVisible();
        assertThat(chip("Due: Today")).isVisible();
        assertThat(cell("Open today")).isVisible();
        assertThat(cell("Open yesterday")).isHidden();

        // A chip opens its input again
        chip("Status").click();
        assertThat(filterValue("Open")).containsText("1");
        filterValue("Open").click();
        assertThat(cell("Open today")).isHidden();
        page.keyboard().press("Escape");

        page.locator(".vortex-filter-bar vaadin-button", new Page.LocatorOptions().setHasText("Clear filters")).click();
        assertThat(page.locator(".vortex-filter-chip")).hasCount(0);
        assertThat(cell("Test Entity 1")).isVisible();
        org.junit.jupiter.api.Assertions.assertFalse(page.url().contains("f="), page.url());
    }

    @Test
    void filtersByTextNumberAndMissingValues() {
        navigateTo("list-power-features");
        openFilter("Name");
        popover().locator("input").first().fill("today");
        assertThat(page.locator(".vortex-filter-results")).hasText("Results: 2");
        page.keyboard().press("Escape");

        openFilter("Amount");
        popover().locator("vaadin-big-decimal-field input").first().fill("1.5");
        assertThat(popover().getByText("Enter a whole number").first()).isVisible();
        assertThat(page.locator(".vortex-filter-results")).hasText("Results: 2");
        popover().locator("vaadin-big-decimal-field input").first().fill("15");
        assertThat(page.locator(".vortex-filter-results")).hasText("Results: 1");
        assertThat(chip("Amount: from 15")).isVisible();
        page.keyboard().press("Escape");
        page.locator(".vortex-filter-bar vaadin-button", new Page.LocatorOptions().setHasText("Clear filters")).click();

        openFilter("Due");
        assertThat(popover().getByText("No value")).isHidden();
        popover().getByText("More options").click();
        popover().getByText("No value").click();
        assertThat(page.locator(".vortex-filter-results")).hasText("Results: 9");
        assertThat(cell("Test Entity 1")).isVisible();
        assertThat(cell("Open today")).isHidden();
    }

    @Test
    void linksWithUnusableFiltersSaySoAndShowTheRest() {
        navigateTo("list-power-features?f=status:in:nonsense&f=amount:num:abc..&f=status:in:done");
        waitForAnyElementContainingText("Some filters in this link no longer work");
        assertThat(page.locator(".vortex-filter-chip")).hasCount(1);
        assertThat(cell("Done today")).isVisible();
        assertThat(cell("Open today")).isHidden();
    }

    private void openFilter(String field) {
        page.locator(".vortex-filter-add").click();
        popover().locator(".vortex-filter-fields vaadin-button", new Locator.LocatorOptions().setHasText(field)).click();
        assertThat(popover().locator(".vortex-filter-editor")).isVisible();
    }

    private Locator popover() {
        return page.locator("vaadin-popover[opened]");
    }

    private Locator filterValue(String label) {
        return popover().locator("vaadin-checkbox", new Locator.LocatorOptions().setHasText(label));
    }

    private Locator chip(String text) {
        return page.locator(".vortex-filter-chip > vaadin-button", new Page.LocatorOptions().setHasText(text));
    }

    private Locator cell(String text) {
        return page.locator("vaadin-grid-cell-content", new Page.LocatorOptions().setHasText(text)).first();
    }

    @Test
    void testSettingsRouteAndCountBadge() {
        navigateTo("list-power-features");
        assertThat(page.locator(".vortex-nav-count-badge").first()).isVisible();

        navigateTo("settings-test");
        assertThat(waitForAnyElementContainingText("Manage application preferences.").first()).isVisible();
        assertThat(waitForAnyElementContainingText("Display Name").first()).isVisible();
        assertThat(waitForAnyElementContainingText("Shown in the workspace header.").first()).isVisible();

        Locator input = page.locator("vaadin-text-field input").first();
        assertThat(input).isVisible();
        input.fill("Settings Updated");
        input.press("Tab");

        assertThat(waitForAnyElementContainingText("Entry successfully saved").first()).isVisible();
        page.reload();
        assertThat(page.locator("vaadin-text-field input").first()).hasValue("Settings Updated");
    }

    @Test
    void settingsCanBeSavedTogether() {
        navigateTo("settings-save-test");
        Locator input = page.locator("vaadin-text-field input").first();
        String before = input.inputValue();
        input.fill("Saved by button");
        input.press("Tab");
        assertThat(page.locator(".vortex-unsaved-badge")).isVisible();
        page.reload();
        assertThat(input).hasValue(before);

        input.fill("Saved by button");
        input.press("Tab");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();
        assertThat(page.locator(".vortex-unsaved-badge")).isHidden();
        page.reload();
        assertThat(input).hasValue("Saved by button");
    }

    @Test
    void pagesOfTheSettingsHaveATitleAndLeadBack() {
        navigateTo("settings-test");
        page.getByText("About this app").click();
        waitForUrlToBe("settings-test/about");
        assertThat(page.locator("h1.vortex-route-title")).hasText("About this app");
        assertThat(page.getByText("Version 1")).isVisible();
        page.locator(".route-back-button").click();
        waitForUrlToBe("settings-test");
        assertThat(page.locator("h1.vortex-route-title")).hasText("App Settings");
    }

    @Test
    void testFormHelpTextHelperTextAndValidator() {
        navigateTo("missing-features-test/1");
        assertThat(page.locator(".vortex-form-help-banner")).isVisible();
        assertThat(waitForAnyElementContainingText("Fill in the record details carefully before saving.").first()).isVisible();
        assertThat(waitForAnyElementContainingText("Visible in lists and search results.").first()).isVisible();

        Locator nameInput = page.locator("vaadin-text-field input").first();
        nameInput.fill("Strict");
        Locator notesInput = page.locator("vaadin-text-area textarea").first();
        notesInput.fill("");
        page.getByRole(AriaRole.BUTTON, new com.microsoft.playwright.Page.GetByRoleOptions().setName("Save")).click();

        assertThat(waitForAnyElementContainingText("Notes are required when Name is Strict.").first()).isVisible();
    }
}
