package com.github.appreciated.vortex_crud.demo.music;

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
}
