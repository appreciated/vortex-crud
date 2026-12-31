package com.github.appreciated.vortex_forge.core.ui.factories.dialog;

import com.github.appreciated.vortex_forge.core.testsupport.VaadinTestEnv;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Aside;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DockedSideDialogTest {

    @Test
    void opensDockedBesideAppOnDesktopAndReplacesPreviousDock() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            RightSideDock.setViewportWidth(env.ui(), 1280);
            assertFalse(RightSideDock.isMobile(env.ui()));

            FormSlideFactory<Object, String, Object> factory = FormSlideFactory.docked("440px");
            assertTrue(factory.isDocked());

            DockedSideDialog first = (DockedSideDialog) factory.instantiateDialog();
            first.setHeaderTitle("Create Item");
            first.add(new Span("Body 1"));
            first.addFooterComponents(new Button("Cancel"), new Button("Save"));
            first.open();

            assertTrue(first.isOpened());
            assertTrue(first.isDocked());
            assertTrue(env.ui().getElement().getClassList().contains("vortex-right-dock-open"));
            assertEquals("440px", env.ui().getElement().getStyle().get("--vortex-right-dock-width"));
            assertEquals(1, env.ui().getChildren().filter(Aside.class::isInstance).count());

            // Opening a second docked dialog replaces the first cleanly
            DockedSideDialog second = (DockedSideDialog) factory.instantiateDialog();
            second.setHeaderTitle("Edit Item");
            second.add(new Span("Body 2"));
            second.open();

            assertFalse(first.isOpened());
            assertFalse(first.isDocked());
            assertTrue(second.isOpened());
            assertTrue(second.isDocked());
            assertEquals(1, env.ui().getChildren().filter(Aside.class::isInstance).count());

            // Closing detaches the dock and restores AppLayout width
            second.close();
            assertFalse(second.isOpened());
            assertFalse(env.ui().getElement().getClassList().contains("vortex-right-dock-open"));
            assertEquals(0, env.ui().getChildren().filter(Aside.class::isInstance).count());
        }
    }

    @Test
    void fallsBackToModalDialogOnMobileViewport() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            RightSideDock.setViewportWidth(env.ui(), 480);
            assertTrue(RightSideDock.isMobile(env.ui()));

            DockedSideDialog dialog = (DockedSideDialog) FormSlideFactory.docked().instantiateDialog();
            dialog.setHeaderTitle("Mobile Form");
            dialog.add(new Span("Mobile Body"));
            dialog.addFooterComponents(new Button("Save"));
            dialog.open();

            assertTrue(dialog.isOpened());
            assertFalse(dialog.isDocked());
            assertFalse(env.ui().getElement().getClassList().contains("vortex-right-dock-open"));
            assertEquals(0, env.ui().getChildren().filter(Aside.class::isInstance).count());

            dialog.close();
            assertFalse(dialog.isOpened());
        }
    }

    @Test
    void defaultFormSlideFactoryKeepsOverlayMode() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            FormSlideFactory<Object, String, Object> overlay = new FormSlideFactory<>();
            assertFalse(overlay.isDocked());
            assertFalse(overlay.instantiateDialog() instanceof DockedSideDialog);
        }
    }

    @Test
    void docksFromTheConfiguredBreakpoint() {
        assertEquals(1220, FormSlideFactory.docked().minViewportWidthPx());
        assertEquals(1300, FormSlideFactory.docked("500px").minViewportWidthPx());
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            RightSideDock.setViewportWidth(env.ui(), 800);
            DockedSideDialog custom = (DockedSideDialog) FormSlideFactory.docked("420px", 700).instantiateDialog();
            custom.open();
            assertTrue(custom.isDocked());

            custom.viewportResized(env.ui(), 700);
            assertTrue(custom.isDocked());
            custom.viewportResized(env.ui(), 699);
            assertFalse(custom.isDocked());
            assertTrue(custom.isOpened());
        }
    }
}
