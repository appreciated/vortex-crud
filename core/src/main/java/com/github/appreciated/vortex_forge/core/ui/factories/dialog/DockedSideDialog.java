package com.github.appreciated.vortex_forge.core.ui.factories.dialog;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ModalityMode;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Aside;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.icon.VaadinIcon;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Responsive {@link Dialog} subclass that docks as a right-hand side panel beside the whole app
 * on wide desktop viewports (default {@code >= 1220px}, i.e. {@code 800px} menu-collapse width
 * plus {@code 420px} dock width) and opens as a standard modal Vaadin {@link Dialog} below that
 * breakpoint. A docked form turns into the dialog when the window gets narrower while it is open.
 */
@CssImport("./vortex-side-panel.css")
public class DockedSideDialog extends Dialog {

    private final String dockWidth;
    private final int minViewportWidthPx;
    private final List<Component> bodyComponents = new ArrayList<>();
    private final List<Component> footerComponents = new ArrayList<>();
    private final List<Component> headerComponents = new ArrayList<>();
    private String titleText = "";
    private boolean dockedOpen;
    private boolean dialogMode;
    private Consumer<Runnable> closeGuard = Runnable::run;

    public DockedSideDialog() {
        this("420px", RightSideDock.MOBILE_BREAKPOINT_PX);
    }

    public DockedSideDialog(String dockWidth) {
        this(dockWidth, RightSideDock.defaultBreakpointFor(dockWidth));
    }

    public DockedSideDialog(String dockWidth, int minViewportWidthPx) {
        this.dockWidth = dockWidth != null && !dockWidth.isBlank() ? dockWidth : "420px";
        this.minViewportWidthPx = minViewportWidthPx > 0
                ? minViewportWidthPx
                : RightSideDock.defaultBreakpointFor(this.dockWidth);
        setCloseOnOutsideClick(true);
        setModality(ModalityMode.VISUAL);
        setDraggable(false);
        setWidth("95vw");
        setMaxWidth("600px");
    }

    @Override
    public void setHeaderTitle(String title) {
        this.titleText = title != null ? title : "";
        super.setHeaderTitle(this.titleText);
    }

    @Override
    public void add(Component... components) {
        if (dialogMode) {
            // Vaadin adds dialogs that open on top of this one
            super.add(components);
            return;
        }
        for (Component c : components) {
            bodyComponents.add(c);
        }
    }

    public void addFooterComponents(Component... components) {
        for (Component c : components) {
            footerComponents.add(c);
        }
    }

    /** Shown between the title and the button that closes the panel. */
    public void addHeaderComponents(Component... components) {
        headerComponents.addAll(List.of(components));
    }

    /** Asked before the user closes the panel or opens another one in its place, and runs what it gets if they may. */
    public void setCloseGuard(Consumer<Runnable> closeGuard) {
        this.closeGuard = closeGuard;
    }

    void confirmClose(Runnable onClose) {
        closeGuard.accept(onClose);
    }

    @Override
    public void open() {
        UI ui = UI.getCurrent();
        if (ui == null) {
            openAsModalDialog();
            return;
        }
        RightSideDock.resolveWidth(ui, width -> {
            if (width >= minViewportWidthPx) {
                RightSideDock.confirmReplace(ui, () -> openDocked(ui));
            } else {
                openAsModalDialog();
            }
        });
    }

    private void openDocked(UI ui) {
        dialogMode = false;
        dockedOpen = true;

        Aside aside = new Aside();
        aside.addClassName("vortex-right-dock");

        Div header = new Div();
        header.addClassName("vortex-right-dock-header");
        H3 heading = new H3(titleText);
        heading.addClassName("vortex-right-dock-title");
        Button closeBtn = new Button(VaadinIcon.CLOSE.create(), e -> confirmClose(this::close));
        closeBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ICON);
        closeBtn.setAriaLabel(getTranslation("button.cancel.title"));
        header.add(heading);
        headerComponents.forEach(header::add);
        header.add(closeBtn);

        Div body = new Div();
        body.addClassName("vortex-right-dock-body");
        bodyComponents.forEach(body::add);

        Div footer = new Div();
        footer.addClassName("vortex-right-dock-footer");
        footerComponents.forEach(footer::add);

        Div resizeHandle = new Div();
        resizeHandle.addClassName("vortex-dock-resize");
        resizeHandle.getElement().setAttribute("role", "separator");
        resizeHandle.getElement().setAttribute("aria-orientation", "vertical");
        resizeHandle.getElement().setAttribute("aria-label", getTranslation("layout.resize"));
        resizeHandle.getElement().executeJs("""
                const handle = this;
                let dragging = false;
                let currentWidth = null;
                handle.addEventListener('pointerdown', e => {
                    dragging = true;
                    handle.setPointerCapture(e.pointerId);
                    document.body.classList.add('vortex-resizing');
                    e.preventDefault();
                });
                handle.addEventListener('pointermove', e => {
                    if (!dragging) return;
                    const max = Math.min(800, Math.max(300, window.innerWidth - 360));
                    currentWidth = Math.max(300, Math.min(max, Math.round(window.innerWidth - e.clientX)));
                    document.body.style.setProperty('--vortex-right-dock-width', currentWidth + 'px');
                });
                const finish = e => {
                    if (!dragging) return;
                    dragging = false;
                    document.body.classList.remove('vortex-resizing');
                    if (currentWidth !== null) {
                        document.cookie = 'vortex-dock-width=' + currentWidth + 'px; path=/; max-age=31536000; SameSite=Lax';
                    }
                };
                handle.addEventListener('pointerup', finish);
                handle.addEventListener('pointercancel', finish);
                """);

        aside.add(resizeHandle, header, body, footer);
        RightSideDock.open(ui, this, aside, dockWidth);
    }

    private void openAsModalDialog() {
        dialogMode = true;
        dockedOpen = false;
        bodyComponents.forEach(super::add);
        footerComponents.forEach(c -> super.getFooter().add(c));
        headerComponents.forEach(c -> super.getHeader().add(c));
        super.open();
    }

    @Override
    public void close() {
        if (dockedOpen) {
            dockedOpen = false;
            RightSideDock.close(UI.getCurrent(), this);
        } else if (dialogMode) {
            dialogMode = false;
            super.close();
        }
    }

    /** Moves the open form into the modal dialog, including its unsaved input, once the dock no longer fits. */
    void viewportResized(UI ui, int width) {
        if (dockedOpen && width < minViewportWidthPx) {
            RightSideDock.close(ui, this);
            openAsModalDialog();
        }
    }

    void markDockedClosed() {
        dockedOpen = false;
    }

    @Override
    public boolean isOpened() {
        return dockedOpen || super.isOpened();
    }

    public boolean isDocked() {
        return dockedOpen;
    }
}
