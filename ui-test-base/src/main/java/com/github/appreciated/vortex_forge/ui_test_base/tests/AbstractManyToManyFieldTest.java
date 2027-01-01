package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.microsoft.playwright.Locator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public abstract class AbstractManyToManyFieldTest extends BaseUITest {

    public String getPath() {
        return "many-to-many-test";
    }

    protected String getExistingItemName() {
        return "Item 1";
    }

    @Test
    void testListingVisible() {
        navigateTo(getPath());
        Locator element = waitForAnyElementContainingText(getExistingItemName());
        String tagName = (String) element.evaluate("el => el.tagName.toLowerCase()");
        assertEquals("vaadin-grid-cell-content", tagName);
    }

    @Test
    void testOpenItemAndSeeRelated() {
        navigateTo(getPath());
        waitForAnyElementContainingText(getExistingItemName()).click();
        waitForUrlToBe(getPath() + "/1");
        // Related entries seeded: Item 2, Item 3
        waitForAnyElementContainingText("Item 2");
        waitForAnyElementContainingText("Item 3");
    }

    @Test
    void testAddEntryToChildCollection() {
        navigateTo(getPath());
        waitForAnyElementContainingText("Item 2").click();
        waitForUrlToBe(getPath() + "/2");
        List<Locator> elements = page.locator("//*[contains(text(), 'Item 3')]").all();
        assertTrue(elements.stream().noneMatch(Locator::isVisible));
        waitForElement("//vaadin-icon[@icon='vaadin:plus']/..").click();
        page.locator("vaadin-multi-select-combo-box input").fill("item 3");
        page.locator("vaadin-multi-select-combo-box-item").getByText("Item 3").click();
        page.keyboard().press("Escape");
        waitForButton("Link").click();
        waitForAnyElementContainingText("Item 3");
    }

    @Test
    void testUncheckEntryInDialogRemovesTheConnection() {
        navigateTo(getPath() + "/1");
        Locator related = page.locator(".vortex-collection-primary:visible");
        assertThat(related).hasCount(2);
        // The button knows the existing connections as well
        waitForElement("//vaadin-icon[@icon='vaadin:plus']/..").click();
        page.locator("vaadin-multi-select-combo-box [part~=toggle-button]").click();
        page.locator("vaadin-multi-select-combo-box-item").getByText("Item 3").click();
        page.keyboard().press("Escape");
        waitForButton("Link").click();
        assertThat(related).hasCount(1);
        assertThat(related).hasText("Item 2");
    }

    @Test
    void testRemoveEntryFromChildCollectionKeepsTheRecord() {
        navigateTo(getPath());
        waitForAnyElementContainingText(getExistingItemName()).click();
        waitForUrlToBe(getPath() + "/1");
        Locator related = page.locator(".vortex-collection-primary:visible");
        assertThat(related).hasCount(2);
        String removed = related.first().textContent();
        page.locator(".actions vaadin-button").first().click();
        assertThat(related).hasCount(1);
        navigateTo(getPath());
        waitForAnyElementContainingText(removed);
        navigateTo(getPath() + "/1");
        assertThat(related).hasCount(1);
        assertThat(related).not().hasText(removed);
    }

    @Test
    void aNewRecordIsSavedWithItsConnections() {
        navigateTo("chips");
        waitForButton("Create").click();
        page.locator("vaadin-dialog vaadin-text-field input").fill("New item");
        page.locator("vaadin-multi-select-combo-box input").fill("item 3");
        page.locator("vaadin-multi-select-combo-box-item").getByText("Item 3").click();
        page.keyboard().press("Escape");
        waitForButton("Save").click();
        waitForAnyElementContainingText("New item").click();
        page.waitForURL("**/chips/*");
        assertThat(page.locator("vaadin-multi-select-combo-box-chip:not([slot=overflow])")).hasText("Item 3");
    }

    @Test
    void testUpdateEntry() {
        navigateTo(getPath());
        waitForAnyElementContainingText(getExistingItemName()).click();
        waitForUrlToBe(getPath() + "/1");
        Locator field = waitForElement("vaadin-text-field").locator("input");
        field.fill("");
        field.fill("Updated Item");
        waitForButton("Save").click();
        waitForUrlToBe(getPath());
        waitForAnyElementContainingText("Updated Item");
    }

    @Test
    void testDeleteEntry() {
        navigateTo(getPath());
        waitForAnyElementContainingText(getExistingItemName()).click();
        waitForUrlToBe(getPath() + "/1");
        waitForButton("Delete").click();
        confirmDelete();
        waitForUrlToBe(getPath());

        // Wait for the grid to refresh and the entity to disappear
        waitForTextToDisappear(getExistingItemName());
        List<Locator> elements = page.locator("//*[contains(text(), '" + getExistingItemName() + "')]").all();
        assertTrue(elements.stream().noneMatch(Locator::isVisible));
    }
}
