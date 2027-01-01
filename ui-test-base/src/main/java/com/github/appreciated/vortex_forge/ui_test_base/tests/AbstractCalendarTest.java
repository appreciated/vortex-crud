package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Base test for Calendar views.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public abstract class AbstractCalendarTest extends BaseUITest {

    @Autowired
    private AtomicInteger updateCalls;

    protected String getPath() {
        return "calendar";
    }

    protected String getFilterValuePresent() {
        return "Event A";
    }

    protected String getFilterValueAbsent() {
        return "Event B";
    }

    /**
     * @return the expected calendar view title or identifier
     */
    protected String getExpectedCalendarTitle() {
        return "Calendar";
    }

    @Test
    void testCalendarVisible() {
        navigateTo(getPath());
        waitForElement(".fc-view");
    }

    @Test
    void testCalendarEventsVisible() {
        navigateTo(getPath());
        waitForElement(".fc-view");
        // Playwright locators pierce shadow DOM by default
        page.locator(".fc-view .fc-event").first().waitFor();
    }

    @Test
    void testFilterIfAvailable() {
        String present = getFilterValuePresent();
        String absent = getFilterValueAbsent();
        if (present == null || absent == null) {
            return;
        }
        navigateTo(getPath());
        Locator filter = waitForElement("vaadin-text-field").locator("input");
        filter.fill(present);
        waitForElementWithTagAndValue("vaadin-text-field", present);
        page.waitForTimeout(500);

        List<Locator> hidden = page.locator("//*[contains(text(), '" + absent + "')]").all()
                .stream()
                .filter(Locator::isVisible)
                .toList();
        assertEquals(0, hidden.size());

        for (int i = 0; i < present.length(); i++) {
            filter.press("Backspace");
        }
        page.waitForTimeout(500);
        waitForAnyElementContainingText(absent);
    }

    @Test
    void usersSwitchFiltersOnAndOff() {
        navigateTo(getPath());
        Locator a = page.locator(".fc-event").getByText("Event A").first();
        Locator b = page.locator(".fc-event").getByText("Event B").first();
        Locator mine = toggle("My events");
        assertThat(a).isVisible();
        assertThat(mine).hasAttribute("aria-pressed", "false");
        assertThat(page.getByText("Unavailable")).hasCount(0);

        toggle("Hide event A").click();
        assertThat(a).isHidden();
        assertThat(b).isVisible();

        toggle("Hide event A").click();
        mine.click();
        assertThat(a).isVisible();
        assertThat(b).isHidden();

        // New records match the filter, and the choice survives opening the page again
        page.locator("vaadin-button[theme~='primary']").first().click();
        assertThat(page.locator("vaadin-dialog vaadin-text-field input")).hasValue("Event A");
        navigateTo(getPath());
        assertThat(mine).hasAttribute("aria-pressed", "true");
        assertThat(a).isVisible();
        assertThat(b).isHidden();
    }

    private Locator toggle(String label) {
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(label));
    }

    @Test
    void laterEventsAreLoadedWhenTheirMonthIsOpened() {
        navigateTo(getPath());
        page.locator(".fc-event").getByText("Event A").first().waitFor();
        Locator later = page.locator(".fc-event").getByText("Event C");
        assertEquals(0, later.count());

        for (int month = 0; month < 3 && later.count() == 0; month++) {
            page.getByLabel("Next period").click();
            page.waitForTimeout(1000);
        }
        later.first().waitFor();
    }

    @Test
    void opensTheConfiguredDate() {
        navigateTo("last-year");
        page.locator(".fc-event").getByText("Event of last year").first().waitFor();
        assertEquals(0, page.locator(".fc-event").getByText("Event A").count());
    }

    @Test
    void daysAreShownAndCreatedWithoutTimes() {
        navigateTo("days");
        LocalDate day = LocalDate.now().withDayOfMonth(10);
        Locator entry = page.locator(".fc-daygrid-day[data-date='" + day + "'] .fc-event");
        entry.getByText("Trip of Event A").first().waitFor();
        assertEquals(0, entry.locator(".fc-event-time").count());

        LocalDate clicked = day.plusDays(10);
        page.locator(".fc-daygrid-day[data-date='" + clicked + "']").click();
        Locator dialog = page.locator("vaadin-dialog");
        dialog.locator("vaadin-text-field input").fill("Workshop");
        assertEquals(List.of(clicked.toString(), clicked.toString()),
                dialog.locator("vaadin-date-picker").all().stream().map(picker -> picker.evaluate("picker => picker.value")).toList());
        waitForButton("Save").click();
        page.locator(".fc-daygrid-day[data-date='" + clicked + "'] .fc-event").getByText("Workshop").first().waitFor();
    }

    @Test
    void testAddButtonVisible() {
        navigateTo(getPath());
        // Check if the add button is visible
        waitForElement("vaadin-button[theme~='primary']");
    }

    @Test
    void calendarDialogSavesOnce() {
        navigateTo(getPath());
        int before = updateCalls.get();
        openEventDialog(page);
        page.locator("vaadin-dialog vaadin-text-field input").fill("Updated event");
        waitForButton("Save").click();
        page.locator(".fc-event").getByText("Updated event").first().waitFor();
        assertEquals(1, updateCalls.get() - before);
    }

    @Test
    void calendarDialogKeepsEditsWhenAnotherUserSavedFirst() {
        navigateTo(getPath());
        openEventDialog(page);
        Locator title = page.locator("vaadin-dialog vaadin-text-field input");
        title.fill("My changes");
        try (Page secondPage = context.newPage()) {
            secondPage.navigate(page.url());
            openEventDialog(secondPage);
            secondPage.locator("vaadin-dialog vaadin-text-field input").fill("Someone else's changes");
            secondPage.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save").setExact(true)).click();
            secondPage.locator(".fc-event").getByText("Someone else's changes").first().waitFor();

            int before = updateCalls.get();
            waitForButton("Save").click();
            page.getByText("This record has changed or been deleted.").first().waitFor();
            assertEquals("My changes", title.inputValue());
            assertEquals(before, updateCalls.get());
        }
    }

    private void openEventDialog(Page page) {
        page.locator(".fc-event").getByText("Event A").first().click();
        page.locator("vaadin-dialog-overlay").waitFor();
    }

    @Test
    void testEventClickOpensDialog() {
        navigateTo(getPath());
        waitForElement(".fc-view");
        page.waitForTimeout(1000);

        List<Locator> events = page.locator(".fc-view .fc-event").all();
        if (!events.isEmpty()) {
            events.get(0).click();
            page.waitForTimeout(500);
            // Check if a dialog opened
            waitForElement("vaadin-dialog-overlay");
        }
    }
}
