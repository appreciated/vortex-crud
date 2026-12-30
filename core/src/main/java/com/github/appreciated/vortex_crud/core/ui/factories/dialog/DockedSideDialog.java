package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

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

/**
 * Responsive {@link Dialog} subclass that docks as a right-hand side panel beside the whole app
 * on desktop viewports ({@code > 900px}) and opens as a standard modal Vaadin {@link Dialog} on
 * mobile viewports ({@code <= 900px}).
 */
@CssImport("./vortex-side-panel.css")
public class DockedSideDialog extends Dialog {

    private final String dockWidth;
    private final List<Component> bodyComponents = new ArrayList<>();
    private final List<Component> footerComponents = new ArrayList<>();
    private String titleText = "";
    private boolean dockedOpen;
    private boolean dialogMode;

    public DockedSideDialog() {
        this("420px");
    }

    public DockedSideDialog(String dockWidth) {
        this.dockWidth = dockWidth != null && !dockWidth.isBlank() ? dockWidth : "420px";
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
        for (Component c : components) {
            bodyComponents.add(c);
        }
    }

    public void addFooterComponents(Component... components) {
        for (Component c : components) {
            footerComponents.add(c);
        }
    }

    @Override
    public void open() {
        UI ui = UI.getCurrent();
        if (ui == null) {
            openAsModalDialog();
            return;
        }
        RightSideDock.resolveWidth(ui, width -> {
            if (width > RightSideDock.MOBILE_BREAKPOINT_PX) {
                openDocked(ui);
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
        Button closeBtn = new Button(VaadinIcon.CLOSE.create(), e -> close());
        closeBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ICON);
        closeBtn.setAriaLabel(getTranslation("button.cancel.title"));
        header.add(heading, closeBtn);

        Div body = new Div();
        body.addClassName("vortex-right-dock-body");
        bodyComponents.forEach(body::add);

        Div footer = new Div();
        footer.addClassName("vortex-right-dock-footer");
        footerComponents.forEach(footer::add);

        aside.add(header, body, footer);
        RightSideDock.open(ui, this, aside, dockWidth);
    }

    private void openAsModalDialog() {
        dialogMode = true;
        dockedOpen = false;
        bodyComponents.forEach(super::add);
        footerComponents.forEach(c -> super.getFooter().add(c));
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
