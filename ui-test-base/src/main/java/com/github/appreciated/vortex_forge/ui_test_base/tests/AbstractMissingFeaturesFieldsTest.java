package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Locator;
import com.github.appreciated.vortex_forge.test.BaseUITest;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public abstract class AbstractMissingFeaturesFieldsTest extends BaseUITest {

    protected abstract String getPath();

    @Test
    void testEntityLoadingAndFields() {
        navigateTo(getPath());
        waitForAnyElementContainingText("Test Entity 1").click();
        waitForUrlToBe(getPath() + "/1");

        // ReferenceField (ManyToOne) - Should show "Ref 1"
        waitForAnyElementContainingText("Ref 1");

        // MultiSelectField (ManyToMany) - Should show "Ref 1", "Ref 2"
        waitForAnyElementContainingText("Ref 1");
        waitForAnyElementContainingText("Ref 2");

        // Markdown - Check for rendered content
        assertThat(page.frameLocator("vaadin-huge-rte .tox-edit-area iframe").locator("body")).containsText("Markdown");

        // FileField - "file.txt"
        waitForAnyElementContainingText("file.txt");

        // BigDecimal - "99.99"
        waitForAnyElementContainingText("99.99");

        // VideoField - "video.mp4" (checking for text presence as VideoField often renders the filename or placeholder)
        // Adjust this if VideoField renders differently (e.g., checks <video> tag)
        waitForAnyElementContainingText("video.mp4");
    }

    @Test
    void createsAMissingReferenceFromItsInput() {
        navigateTo(getPath());
        waitForAnyElementContainingText("Test Entity 1").click();
        waitForUrlToBe(getPath() + "/1");
        Locator input = page.getByRole(AriaRole.COMBOBOX, new Page.GetByRoleOptions().setName("Referenced"));
        Locator dialog = page.getByRole(AriaRole.DIALOG);
        assertThat(input).hasValue("Ref 1");

        input.fill("ref 2");
        input.press("Enter");
        assertThat(input).hasValue("Ref 2");
        assertThat(dialog).hasCount(0);

        input.fill("Ref 9");
        input.press("Enter");
        assertThat(dialog.getByLabel("Reference name")).hasValue("Ref 9");
        dialog.getByText("Cancel").click();
        assertThat(dialog).hasCount(0);
        assertThat(input).hasValue("Ref 2");

        input.fill("Ref 9");
        page.locator(".vortex-reference-create").click();
        assertThat(dialog).hasCount(1);
        assertThat(dialog.getByLabel("Reference name")).hasValue("Ref 9");
        dialog.getByText("Save").click();
        assertThat(dialog).hasCount(0);
        assertThat(input).hasValue("Ref 9");

        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();
        waitForUrlToBe(getPath());
        waitForAnyElementContainingText("Test Entity 1").click();
        assertThat(input).hasValue("Ref 9");
    }
}
