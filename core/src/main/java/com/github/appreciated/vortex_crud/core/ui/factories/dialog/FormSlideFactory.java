package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

import com.vaadin.flow.component.ModalityMode;
import com.vaadin.flow.component.dialog.Dialog;

/**
 * Dialog factory that renders the form as a slide-in panel from the right.
 * <p>
 * Use {@link #docked()} (or {@code new FormSlideFactory<>(true)}) to dock the form beside the
 * entire application on desktop viewports while automatically falling back to a modal
 * {@link Dialog} on mobile viewports ({@code <= 900px}).
 */
public class FormSlideFactory<ModelClass, FieldType, RepositoryType>
        extends AbstractFormDialogFactory<ModelClass, FieldType, RepositoryType> {

    private final boolean docked;
    private final String width;

    public FormSlideFactory() {
        this(false, "400px");
    }

    public FormSlideFactory(boolean docked) {
        this(docked, "420px");
    }

    public FormSlideFactory(boolean docked, String width) {
        this.docked = docked;
        this.width = width != null && !width.isBlank() ? width : "420px";
    }

    public static <ModelClass, FieldType, RepositoryType> FormSlideFactory<ModelClass, FieldType, RepositoryType> docked() {
        return new FormSlideFactory<>(true);
    }

    public static <ModelClass, FieldType, RepositoryType> FormSlideFactory<ModelClass, FieldType, RepositoryType> docked(String width) {
        return new FormSlideFactory<>(true, width);
    }

    public boolean isDocked() {
        return docked;
    }

    @Override
    protected Dialog instantiateDialog() {
        if (docked) {
            return new DockedSideDialog(width);
        }
        Dialog dialog = new Dialog();
        dialog.setCloseOnOutsideClick(true);
        dialog.setModality(ModalityMode.VISUAL);
        dialog.setDraggable(false);
        dialog.addClassName("form-slide-dialog");
        dialog.setWidth(width);
        dialog.setTop("0");
        dialog.setHeightFull();
        dialog.setLeft("calc(100% - " + width + ")");
        return dialog;
    }
}
