package com.github.appreciated.vortex_crud.demo.resourceplanner;

import com.github.appreciated.vortex_crud.ui_test_base.BaseUITest;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ContextConfiguration;

import java.nio.file.Path;

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.EMAIL_TEMPLATES;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ContextConfiguration(initializers = OwnDatabase.class)
class EmailTemplateEditorTest extends BaseUITest {

    private static final String SUBJECT = "Appointment Confirmed - {{date}} at {{time}}";

    @LocalServerPort
    private int port;

    @Autowired
    private DSLContext dsl;

    @BeforeEach
    void openTemplate() {
        page.navigate("http://127.0.0.1:" + port + "/login");
        page.locator("input[name=username]").fill("max@mustermann.de");
        page.locator("input[name=password]").fill("password");
        page.locator("input[name=password]").press("Enter");
        page.waitForURL(url -> !url.endsWith("/login"));
        navigateTo("email-templates/1");
    }

    /** Other tests with the same application context share the database. */
    @AfterEach
    void restoreSubject() {
        dsl.update(EMAIL_TEMPLATES).set(EMAIL_TEMPLATES.SUBJECT, SUBJECT).where(EMAIL_TEMPLATES.ID.eq(1)).execute();
    }

    @Test
    void subjectIsOneLineOfPlainTextWithPlaceholders() {
        Locator subject = page.locator(".slotwell-subject .mce-content-body");
        Locator controls = page.locator(".slotwell-subject-controls .tox-toolbar__primary");
        assertThat(subject).hasText(SUBJECT);
        assertThat(controls).isHidden();

        subject.click();
        assertThat(controls).isVisible();
        assertOpaque(page.locator(".slotwell-subject-controls .tox-hugerte-inline"));
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("build/subject-popup.png")));
        subject.press("Control+A");
        subject.press("Control+B");
        subject.press("End");
        subject.press("Enter");
        subject.pressSequentially(" & {{pers");
        assertThat(page.locator(".tox-autocompleter")).containsText("{{person_name}}");
        subject.press("Enter");
        assertThat(subject).containsText("& {{person_name}}");
        page.evaluate("hugerte.activeEditor.execCommand('mceInsertClipboardContent', false, {text: ' in\\nroom '})");
        assertThat(subject).containsText("in room");
        assertThat(subject.locator("p")).hasCount(1);

        controls.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Insert placeholder")).click();
        assertOpaque(page.locator(".tox-menu"));
        page.locator(".tox-menu [role=menuitem]").filter(new Locator.FilterOptions().setHasText("{{room_name}}")).click();
        assertThat(subject).containsText("{{room_name}}");

        page.getByLabel("Name").click();
        assertThat(controls).isHidden();
        waitForButton("Save").click();
        page.waitForURL(url -> !url.endsWith("/1"));
        assertEquals(SUBJECT + " & {{person_name}} in room {{room_name}}",
                dsl.select(EMAIL_TEMPLATES.SUBJECT).from(EMAIL_TEMPLATES).where(EMAIL_TEMPLATES.ID.eq(1)).fetchSingle().value1());
    }

    /** Draws the background color over nothing and reads how much of it covers. */
    private static void assertOpaque(Locator popup) {
        assertEquals(255, popup.evaluate("""
                element => {
                    const canvas = document.createElement('canvas').getContext('2d');
                    canvas.fillStyle = getComputedStyle(element).backgroundColor;
                    canvas.fillRect(0, 0, 1, 1);
                    return canvas.getImageData(0, 0, 1, 1).data[3];
                }"""));
    }

    @Test
    void bodyInsertsPlaceholdersFromTheToolbarAndWhileTyping() {
        Locator text = page.frameLocator("vaadin-huge-rte .tox-edit-area iframe").locator("body");
        assertThat(text).containsText("Dear {{customer_name}}");
        assertThat(text).not().containsText("{{status}}");

        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Insert placeholder")).click();
        page.locator(".tox-menu [role=menuitem]").filter(new Locator.FilterOptions().setHasText("{{status}}")).click();
        assertThat(text).containsText("{{status}}");

        text.press("Control+End");
        text.pressSequentially(" {{prev");
        page.locator(".tox-autocompleter .tox-collection__item")
                .filter(new Locator.FilterOptions().setHasText("{{previous_time}}")).click();
        assertThat(text).containsText("{{previous_time}}");
        assertThat(text).not().containsText("{{prev{{");
    }
}
