package com.github.appreciated.vortex_forge.core.ui.factories.dialog;

import com.vaadin.flow.component.dialog.Dialog;

import static com.vaadin.flow.component.ModalityMode.VISUAL;

/**
 * Default modal dialog factory for rendering CRUD forms.
 */
public class FormDialogFactory<ModelClass, FieldType, RepositoryType>
        extends AbstractFormDialogFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    protected Dialog instantiateDialog() {
        Dialog dialog = new Dialog();
        dialog.setMaxWidth("min(1200px, 96vw)");
        dialog.setModality(VISUAL);
        dialog.setDraggable(false);
        dialog.setMinWidth("min(500px, 96vw)");
        return dialog;
    }
}
