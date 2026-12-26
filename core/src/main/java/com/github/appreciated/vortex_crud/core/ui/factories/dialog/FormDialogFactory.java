package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

import com.vaadin.flow.component.Unit;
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
        dialog.setMaxWidth("1200px");
        dialog.setModality(VISUAL);
        dialog.setDraggable(false);
        dialog.setMinWidth(500, Unit.PIXELS);
        return dialog;
    }
}
