package com.github.appreciated.vortex_crud.demo.music;

import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.Page;
import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.ui_test_base.ReadmeScreenshots;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "vaadin.productionMode=true"
})
@EnabledIfSystemProperty(named = "captureScreenshots", matches = "true")
class ReadmeScreenshotCaptureTest extends ReadmeScreenshots {
    @Test
    void captureDemo() {
        capture("discover", "screenshot-fader.png", ".sleeve4", false);
        capture("library?view=artist&q=2", "screenshot-fader-artist.png", ".credits", false);
    }

    @Test
    void capturePlaylist() {
        capture("library", "screenshot-fader-playlist.png", "vaadin-button[aria-label^='Add']", false, page -> {
            page.getByText("New playlist", new Page.GetByTextOptions().setExact(true)).click();
            page.locator("vaadin-dialog vaadin-text-field input").fill("Night drive");
            page.getByText("Create", new Page.GetByTextOptions().setExact(true)).click();
            page.waitForURL("**view=playlist**");
            String playlist = page.url();
            for (int track = 0; track < 4; track++) {
                page.navigate(playlist.substring(0, playlist.indexOf("library")) + "library");
                page.locator("vaadin-button[aria-label^='Add']").nth(track).click();
                page.locator("vaadin-dialog vaadin-button:has-text('Night drive')").click();
                page.waitForLoadState(LoadState.NETWORKIDLE);
            }
            page.navigate(playlist);
            page.waitForSelector("vaadin-button:has-text('Shuffle')");
        });
    }
}
