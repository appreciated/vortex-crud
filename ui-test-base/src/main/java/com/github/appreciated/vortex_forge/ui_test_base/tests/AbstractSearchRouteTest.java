package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.github.appreciated.vortex_forge.core.service.GlobalSearchService;
import com.github.appreciated.vortex_forge.test.BaseUITest;
import com.microsoft.playwright.Locator;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Base test for Search Route / Global Search functionality.
 */
public abstract class AbstractSearchRouteTest extends BaseUITest {

    @MockitoSpyBean
    private GlobalSearchService<?, ?, ?> globalSearchService;

    @Test
    void testGlobalSearch() {
        navigateTo("grid"); // Navigate to grid route to ensure app is loaded

        Locator input = page.locator(".vortex-global-search-input input");
        Locator results = page.locator(".vortex-search-result");
        assertThat(page.locator("vaadin-button.vortex-global-search")).isVisible();
        page.keyboard().press("Control+k");
        assertThat(input).isFocused();
        input.fill("Item");
        assertThat(results).hasCount(2);
        assertThat(page.locator(".vortex-search-group")).hasText("Grid");
        assertThat(results.first()).hasAttribute("aria-selected", "true");
        page.keyboard().press("ArrowDown");
        assertThat(results.last()).hasAttribute("aria-selected", "true");
        // The first time clears the text, the second time closes the search
        page.keyboard().press("Escape");
        assertThat(results).hasCount(0);
        page.keyboard().press("Escape");
        assertThat(input).hasCount(0);

        page.locator("vaadin-button.vortex-global-search").click();
        input.fill("Test");
        assertThat(results).hasCount(1);
        assertThat(results.locator(".vortex-search-result-title")).hasText("Test Item");
        verify(globalSearchService, times(1)).search(eq("Test"), any());
        page.keyboard().press("Enter");
        assertThat(input).hasCount(0);

        // After selection, it should navigate to the item's detail view (e.g. form)
        // We can check if the URL changed or if the form is visible.
        // Assuming the test data navigates to a form for the item.
        assertThat(page.locator("vaadin-form-layout")).isVisible();
    }
}
