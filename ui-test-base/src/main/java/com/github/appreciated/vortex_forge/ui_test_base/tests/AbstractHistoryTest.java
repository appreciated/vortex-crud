package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.validation.ConfigurationI18nValidator;
import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** The history of a record in its form, and the list of deleted records. */
public abstract class AbstractHistoryTest extends BaseUITest {
    @Autowired
    private VortexConfigService<?, ?, ?> configService;
    @Autowired
    private ConfigurationI18nValidator texts;

    @Test
    void formShowsWhoChangedWhat() {
        openGarden();
        page.getByLabel("Title").fill("Orchard");
        page.getByLabel("Title").blur();
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();
        assertThat(page.locator("vaadin-grid-cell-content").getByText("Orchard")).isVisible();

        navigateTo("items/2");
        page.locator(".vortex-history-button").click();
        Locator entry = page.locator(".vortex-history-entry");
        assertThat(entry).hasCount(1);
        assertThat(entry).containsText("Tester");
        assertThat(entry.locator(".vortex-history-change")).hasCount(1);
        assertThat(entry.locator(".vortex-history-change")).containsText("Title");
        assertThat(entry.locator(".vortex-history-old")).hasText("Garden");
        assertThat(entry.locator(".vortex-history-change")).containsText("Orchard");
    }

    /** Changes a record as a client with this API key, or as a user of the application if it is null. */
    protected abstract void rename(int id, String title, String apiKey);

    @Test
    void changesThroughTheApiNameTheKey() {
        rename(2, "Meadow", "Import");
        rename(2, "Orchard", null);
        navigateTo("items/2");
        page.locator(".vortex-history-button").click();
        Locator entries = page.locator(".vortex-history-entry");
        assertThat(entries).hasCount(2);
        assertThat(entries.first().locator(".vortex-history-api-key")).hasCount(0);
        assertThat(entries.last().locator(".vortex-history-api-key")).hasText("via API key “Import”");
    }

    @Test
    void deletedRecordsCanBeRestored() {
        openGarden();
        page.locator(".vortex-delete-button").click();
        Locator confirm = page.locator("vaadin-confirm-dialog");
        assertThat(confirm).containsText("restore it from the trash");
        confirm.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Delete")).click();
        assertThat(cell("House")).isVisible();
        assertThat(cell("Garden")).hasCount(0);

        navigateTo("trash");
        assertThat(cell("House")).hasCount(0);
        assertThat(cell("Garden")).isVisible();
        page.locator("vaadin-grid vaadin-checkbox").last().click();
        page.locator(".vortex-trash-restore").click();
        assertThat(cell("Garden")).not().isVisible();

        openGarden();
        page.locator(".vortex-history-button").click();
        assertThat(page.locator(".vortex-history-entry")).containsText(new String[]{"restored", "deleted"});
    }

    @Test
    void referencesAreSortedAndFoundInSeveralFields() {
        navigateTo("items/2");
        Locator parent = page.getByRole(AriaRole.COMBOBOX, new Page.GetByRoleOptions().setName("Parent"));
        Locator offered = page.locator("vaadin-combo-box-item:not([hidden])");
        parent.click();
        parent.press("ArrowDown");
        assertThat(offered).hasText(new String[]{"Fence", "Garden", "House"});
        parent.fill("OPE");
        assertThat(offered).hasText(new String[]{"Fence", "Garden", "House"});
        parent.fill("ou");
        assertThat(offered).hasCount(0);
        parent.fill("ous");
        assertThat(offered).hasText(new String[]{"House"});
    }

    /** From the list, because the form leads back to it. */
    private void openGarden() {
        navigateTo("items");
        cell("Garden").click();
        assertThat(page.locator(".vortex-delete-button")).isVisible();
    }

    private Locator cell(String text) {
        return page.locator("vaadin-grid-cell-content").getByText(text);
    }

    @Test
    void textsAreComplete() {
        assertEquals(List.of(), texts.validateAndCollectErrors(configService.configuration()).stream()
                .filter(error -> error.contains("history") || error.contains("trash") || error.contains("bulk")).toList());
    }
}
