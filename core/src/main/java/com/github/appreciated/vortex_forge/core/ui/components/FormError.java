package com.github.appreciated.vortex_forge.core.ui.components;

import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;

/** Tells inside a form why it could not be saved. Stays visible until the next attempt. */
@CssImport("./vortex-side-panel.css")
public class FormError extends Div {

    public FormError() {
        addClassName("vortex-form-error");
        getElement().setAttribute("role", "alert");
        setVisible(false);
    }

    public void show(HookValidationException rejected) {
        show(rejected.getMessage(this));
    }

    public void show(String message) {
        setText(message);
        setVisible(true);
        getElement().executeJs("this.scrollIntoView({block: 'nearest'})");
    }

    public void clear() {
        setVisible(false);
    }
}
