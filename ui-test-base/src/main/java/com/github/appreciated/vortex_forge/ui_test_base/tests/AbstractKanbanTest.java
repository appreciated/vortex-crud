package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Mouse;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.BoundingBox;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Base test for Kanban views.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public abstract class AbstractKanbanTest extends BaseUITest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AtomicInteger updateCalls;

    protected String getPath() {
        return "tasks";
    }

    protected String getFilterValuePresent() {
        return "Task A";
    }

    protected String getFilterValueAbsent() {
        return "Task B";
    }

    /**
     * @return the column titles that should be present
     */
    protected String[] getExpectedColumnTitles() {
        return new String[]{"Option1", "Option2", "Option3"};
    }

    @Test
    void testKanbanColumnsVisible() {
        navigateTo(getPath());
        for (String column : getExpectedColumnTitles()) {
            waitForAnyElementContainingText(column);
        }
    }

    @Test
    void emptyBoardShowsNotice() {
        navigateTo(getPath());
        Locator notice = page.locator(".kanban-empty");
        assertThat(notice).isHidden();
        Locator filter = waitForElement("vaadin-text-field").locator("input");
        filter.fill("No matching task");
        assertThat(notice).isVisible();
        assertThat(notice).hasText("No items found");
        filter.fill("");
        assertThat(notice).isHidden();
    }

    @Test
    void cardsShowDetails() {
        navigateTo(getPath());
        Locator card = page.locator(".kanban-card-wrapper").filter(new Locator.FilterOptions().setHasText("Task B"));
        assertThat(card.locator(".vortex-chip")).hasText("Option1");
        assertThat(card.locator(".kanban-card-details")).containsText(": 1");
    }

    @Test
    void aBoardWithAParentOnlyShowsItsRecords() {
        navigateTo("boards/1/tasks");
        waitForAnyElementContainingText("Task A");
        assertEquals(0, page.getByText("Task B").count());
    }

    @Test
    void aFormBelowARecordShowsThatRecord() {
        navigateTo("boards/1/edit");
        waitForElementWithTagAndValue("vaadin-text-field", "Task A");
    }

    @Test
    void scopedSidebarReflectsCurrentRecordAndRestoresGlobalMenu() {
        navigateTo(getPath());
        Locator drawer = page.locator("vaadin-app-layout [slot='drawer']");
        drawer.locator("vaadin-side-nav-item[path='tasks']").waitFor();
        assertEquals(0, drawer.locator(".vortex-scoped-nav-header").count());

        navigateTo("boards/1");
        drawer.locator(".vortex-scoped-nav-header").getByText("Task A").waitFor();
        drawer.locator("vaadin-side-nav-item[path='boards/1/tasks']").waitFor();

        drawer.locator("vaadin-side-nav-item[path='boards/1/tasks']").click();
        page.waitForURL("**/boards/1/tasks");
        drawer.locator(".vortex-scoped-nav-header").getByText("Task A").waitFor();

        drawer.locator("vaadin-side-nav-item[path='boards']").click();
        page.waitForURL("**/boards");
        assertEquals(0, drawer.locator(".vortex-scoped-nav-header").count());
        drawer.locator("vaadin-side-nav-item[path='tasks']").waitFor();
    }

    @Test
    void phonesShowTheWholeCreateDialog() {
        page.setViewportSize(390, 844);
        navigateTo(getPath());
        waitForButton("Create").click();
        var save = page.locator("vaadin-dialog").getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Save"));
        assertThat(save).isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
        assertThat(page.locator("vaadin-dialog vaadin-text-field").first()).isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void kanbanEditSavesOnce() {
        navigateTo(getPath());
        int before = updateCalls.get();
        page.getByText("Task A", new Page.GetByTextOptions().setExact(true)).first().click();
        page.waitForURL("**/tasks/*");
        waitForElement("vaadin-text-field").locator("input").fill("Updated task");
        waitForButton("Save").click();
        page.waitForURL("**/tasks");
        page.getByText("Updated task", new Page.GetByTextOptions().setExact(true)).first().waitFor();
        assertEquals(1, updateCalls.get() - before);
    }

    @Test
    void formRouteKeepsEditsWhenAnotherUserSavedFirst() {
        navigateTo("boards/1/edit");
        Locator title = waitForElement("vaadin-text-field").locator("input");
        title.fill("My changes");
        try (Page secondPage = context.newPage()) {
            // Give the form a previous page to return to after saving.
            secondPage.navigate(page.url().replace("/1/edit", ""));
            secondPage.navigate(page.url());
            secondPage.locator("vaadin-text-field input").fill("Someone else's changes");
            secondPage.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save").setExact(true)).click();
            secondPage.waitForURL("**/boards");

            int before = updateCalls.get();
            waitForButton("Save").click();
            page.getByText("This record has changed or been deleted.").first().waitFor();
            assertEquals("My changes", title.inputValue());
            assertEquals(before, updateCalls.get());
        }
    }

    @Test
    void recordsWithACustomPageCanBeCreated() {
        navigateTo("boards");
        waitForButton("Create").click();
        waitForButton("Save");
    }

    private Locator getGridForColumn(String title) {
        Locator header = waitForElement("//h4[contains(text(), '" + title + "')]");
        Locator wrapper = header.locator("xpath=../..");
        return wrapper.locator("vaadin-grid");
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
    void testDragAndDropUpdatesStatus() {
        navigateTo(getPath());

        Locator sourceGrid = getGridForColumn(getExpectedColumnTitles()[0]);
        Locator targetGrid = getGridForColumn(getExpectedColumnTitles()[1]);

        Locator sourceRow = sourceGrid.locator("tbody#items tr").first();
        String taskText = getTaskTitle(sourceGrid, sourceRow);
        Locator targetBody = targetGrid.locator("tbody#items");

        // Use manual drag and drop for Vaadin Grid compatibility
        dragToCenter(sourceRow, targetBody);

        page.waitForTimeout(3000);

        // Check if taskText is now in targetGrid
        List<Locator> targetRows = targetGrid.locator("tbody#items tr").all();
        assertTrue(targetRows.stream().anyMatch(row -> getTaskTitle(targetGrid, row).contains(taskText)));
    }

    @Test
    void testDragAndDropReordersWithinColumn() {
        navigateTo(getPath());

        Locator grid = getGridForColumn(getExpectedColumnTitles()[0]);
        Locator firstRow = grid.locator("tbody#items tr").first();
        String text = getTaskTitle(grid, firstRow);
        Locator lastRow = grid.locator("tbody#items tr").last();

        // Use manual drag and drop for Vaadin Grid compatibility
        dragToBottom(firstRow, lastRow);

        // Wait for reorder
        page.waitForTimeout(1000);

        List<Locator> rows = grid.locator("tbody#items tr").all();
        assertTrue(!rows.isEmpty() && getTaskTitle(grid, rows.getLast()).contains(text));

        page.reload();

        Locator refreshedGrid = getGridForColumn(getExpectedColumnTitles()[0]);
        // Wait for grid to load
        refreshedGrid.waitFor();
        page.waitForTimeout(1000);

        List<Locator> refreshedRows = refreshedGrid.locator("tbody#items tr").all();
        assertTrue(!refreshedRows.isEmpty() && getTaskTitle(refreshedGrid, refreshedRows.getLast()).contains(text));
    }

    @Test
    void testFractionalIndexReordering() {
        navigateTo(getPath());

        Locator col1 = getGridForColumn(getExpectedColumnTitles()[0]);
        Locator col2 = getGridForColumn(getExpectedColumnTitles()[1]);

        // Wait for rows to load in Col 1
        Locator items1 = col1.locator("tbody#items tr");
        items1.first().waitFor();

        // Ensure we have enough items to test
        assertTrue(items1.count() >= 2, "Column 1 needs at least 2 items for this test");

        Locator items2 = col2.locator("tbody#items tr");
        items2.first().waitFor();
        assertTrue(items2.count() >= 1, "Column 2 needs at least 1 item for this test");

        // Capture initial state dynamically
        String textA = getTaskTitle(col1, items1.nth(0));
        String textB = getTaskTitle(col1, items1.nth(1));

        Locator taskB = items1.nth(1);
        Locator taskC = items2.nth(0);
        String textC = getTaskTitle(col2, taskC);

        // Perform manual drag without explicit server wait (simplified for robustness)
        // Drag C to B, aiming for top edge to drop above (between A and B)
        dragAndDrop(taskC, taskB);

        page.waitForTimeout(1000);

        // Verify order in Col 1: A, C, B
        verifyColumnOrder(col1, items1, textA, textC, textB);

        // Verify persistence
        page.reload();
        col1 = getGridForColumn(getExpectedColumnTitles()[0]);
        col1.waitFor();
        Locator refreshedItems1 = col1.locator("tbody#items tr");
        refreshedItems1.first().waitFor();
        page.waitForTimeout(1000);

        verifyColumnOrder(col1, refreshedItems1, textA, textC, textB);
    }

    @Test
    void cardsCanBeDroppedBetweenConsecutivePositions() {
        dropTaskCAndThenTaskDAboveTheSecondCard();
    }

    @Test
    void cardsWithoutAPositionCanBeOrdered() {
        jdbc.update("update kanban_tasks set row_index = null");
        dropTaskCAndThenTaskDAboveTheSecondCard();
    }

    private void dropTaskCAndThenTaskDAboveTheSecondCard() {
        navigateTo(getPath());
        Locator column = getGridForColumn(getExpectedColumnTitles()[0]);
        Locator cards = column.locator("tbody#items tr");
        for (int source : new int[]{1, 2}) {
            Locator card = getGridForColumn(getExpectedColumnTitles()[source]).locator("tbody#items tr").first();
            card.waitFor();
            cards.nth(1).waitFor();
            dragAndDrop(card, cards.nth(1));
            page.waitForTimeout(1000);
        }
        verifyColumnOrder(column, cards, "Task A", "Task D", "Task C", "Task B");

        page.reload();
        cards.nth(3).waitFor();
        page.waitForTimeout(1000);
        verifyColumnOrder(column, cards, "Task A", "Task D", "Task C", "Task B");
    }

    private void dragAndDrop(Locator source, Locator target) {
        source.hover();
        page.mouse().down();

        // Move mouse slightly to initiate drag event
        BoundingBox box = source.boundingBox();
        page.mouse().move(box.x + box.width / 2 + 10, box.y + box.height / 2 + 10);
        page.waitForTimeout(200); // Wait for drag start

        // Move to target
        BoundingBox targetBox = target.boundingBox();
        // Drop on top 25% of target to trigger "Above" (Between A and B)
        double dropX = targetBox.x + targetBox.width / 2;
        double dropY = targetBox.y + targetBox.height * 0.25;

        // Move in steps to ensure drag event is processed
        page.mouse().move(dropX, dropY, new Mouse.MoveOptions().setSteps(5));
        page.waitForTimeout(500); // Wait for drop target activation
        page.mouse().up();
    }

    private void dragToCenter(Locator source, Locator target) {
        source.hover();
        page.mouse().down();

        // Move mouse slightly to initiate drag event
        BoundingBox box = source.boundingBox();
        page.mouse().move(box.x + box.width / 2 + 10, box.y + box.height / 2 + 10);
        page.waitForTimeout(200); // Wait for drag start

        // Move to target center
        BoundingBox targetBox = target.boundingBox();
        double dropX = targetBox.x + targetBox.width / 2;
        double dropY = targetBox.y + targetBox.height / 2;

        // Move in steps to ensure drag event is processed
        page.mouse().move(dropX, dropY, new Mouse.MoveOptions().setSteps(5));
        page.waitForTimeout(500); // Wait for drop target activation
        page.mouse().up();
    }

    private void dragToBottom(Locator source, Locator target) {
        source.hover();
        page.mouse().down();

        // Move mouse slightly to initiate drag event
        BoundingBox box = source.boundingBox();
        page.mouse().move(box.x + box.width / 2 + 10, box.y + box.height / 2 + 10);
        page.waitForTimeout(200); // Wait for drag start

        // Move to target bottom - drop below the element
        BoundingBox targetBox = target.boundingBox();
        double dropX = targetBox.x + targetBox.width / 2;
        double dropY = targetBox.y + targetBox.height - 5; // Drop near the bottom edge to trigger "below"

        // Move in steps to ensure drag event is processed
        page.mouse().move(dropX, dropY, new Mouse.MoveOptions().setSteps(5));
        page.waitForTimeout(500); // Wait for drop target activation
        page.mouse().up();
    }

    private String getTaskTitle(Locator grid, Locator row) {
        String text = row.innerText();
        if (!text.trim().isEmpty()) return text;

        Locator slot = row.locator("slot").first();
        if (slot.count() > 0) {
            String slotName = slot.getAttribute("name");
            if (slotName != null) {
                // Find content in grid (Light DOM) with matching slot
                Locator content = grid.locator("vaadin-grid-cell-content[slot='" + slotName + "']");
                if (content.count() > 0) {
                    Locator h4 = content.locator("h4");
                    if (h4.count() > 0) return h4.innerText();
                    return content.innerText();
                }
            }
        }
        return "";
    }

    private void verifyColumnOrder(Locator grid, Locator items, String... expectedTitles) {
        // Assert we have at least as many items as expected
        assertTrue(items.count() >= expectedTitles.length, "Column has fewer items than expected. Found: " + items.count() + ", Expected at least: " + expectedTitles.length);

        List<String> foundTitles = new ArrayList<>();
        for (int i = 0; i < expectedTitles.length; i++) {
            String text = getTaskTitle(grid, items.nth(i));
            foundTitles.add(text);
            assertTrue(text.contains(expectedTitles[i]), "Expected " + expectedTitles[i] + " at index " + i + " but found " + text + ". Checked list: " + foundTitles);
        }
    }
}
