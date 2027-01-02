package com.github.appreciated.vortex_forge.core.ui.factories.dialog;

import com.vaadin.flow.component.ModalityMode;
import com.vaadin.flow.component.dialog.Dialog;

/**
 * Dialog factory that renders the form as a slide-in panel from the right.
 * <p>
 * Use {@link #docked()} (or {@code new FormSlideFactory<>(true)}) to dock the form beside the
 * entire application on wide viewports (default {@code >= 800px + dockWidth}, i.e. {@code 1220px}
 * for the default {@code 420px} dock) while automatically falling back to a modal {@link Dialog}
 * below that breakpoint. Pass a custom breakpoint via {@link #docked(String, int)}.
 */
public class FormSlideFactory<ModelClass, FieldType, RepositoryType>
        extends AbstractFormDialogFactory<ModelClass, FieldType, RepositoryType> {

    private final boolean docked;
    private final String width;
    private final boolean explicitWidth;
    private final int minViewportWidthPx;

    public FormSlideFactory() {
        this(false, "400px", false, RightSideDock.MOBILE_BREAKPOINT_PX);
    }

    public FormSlideFactory(boolean docked) {
        this(docked, "420px", false, RightSideDock.MOBILE_BREAKPOINT_PX);
    }

    public FormSlideFactory(boolean docked, String width) {
        this(docked, width, width != null && !width.isBlank(), RightSideDock.defaultBreakpointFor(width));
    }

    public FormSlideFactory(boolean docked, String width, int minViewportWidthPx) {
        this(docked, width, width != null && !width.isBlank(), minViewportWidthPx);
    }

    private FormSlideFactory(boolean docked, String width, boolean explicitWidth, int minViewportWidthPx) {
        this.docked = docked;
        this.width = width != null && !width.isBlank() ? width : "420px";
        this.explicitWidth = explicitWidth;
        this.minViewportWidthPx = minViewportWidthPx > 0
                ? minViewportWidthPx
                : RightSideDock.defaultBreakpointFor(this.width);
    }

    public static <ModelClass, FieldType, RepositoryType> FormSlideFactory<ModelClass, FieldType, RepositoryType> docked() {
        return new FormSlideFactory<>(true);
    }

    public static <ModelClass, FieldType, RepositoryType> FormSlideFactory<ModelClass, FieldType, RepositoryType> docked(String width) {
        return new FormSlideFactory<>(true, width);
    }

    /**
     * Docks beside the application when the viewport is at least {@code minViewportWidthPx} wide,
     * and falls back to a modal dialog below that breakpoint.
     */
    public static <ModelClass, FieldType, RepositoryType> FormSlideFactory<ModelClass, FieldType, RepositoryType> docked(String width, int minViewportWidthPx) {
        return new FormSlideFactory<>(true, width, minViewportWidthPx);
    }

    public boolean isDocked() {
        return docked;
    }

    public int minViewportWidthPx() {
        return minViewportWidthPx;
    }

    @Override
    protected Dialog instantiateDialog(com.github.appreciated.vortex_forge.core.service.VortexContext<ModelClass, FieldType, RepositoryType> context) {
        if (docked && !explicitWidth && context != null && context.configService() != null
                && context.configService().configuration() != null) {
            String appDockWidth = context.configService().configuration().dockWidth();
            if (appDockWidth != null && !appDockWidth.isBlank()) {
                return new DockedSideDialog(appDockWidth);
            }
        }
        return instantiateDialog();
    }

    @Override
    protected Dialog instantiateDialog() {
        if (docked) {
            return new DockedSideDialog(width, minViewportWidthPx);
        }
        Dialog dialog = new Dialog();
        dialog.setCloseOnOutsideClick(true);
        dialog.setModality(ModalityMode.VISUAL);
        dialog.setDraggable(false);
        dialog.addClassName("form-slide-dialog");
        dialog.setWidth("min(" + width + ", 100vw)");
        dialog.setTop("0");
        dialog.setHeightFull();
        dialog.setLeft("max(0px, calc(100% - " + width + "))");
        return dialog;
    }
}
