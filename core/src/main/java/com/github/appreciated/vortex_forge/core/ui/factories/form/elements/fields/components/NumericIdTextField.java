package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.components;

import com.vaadin.flow.component.textfield.TextField;

/**
 * A read-only TextField component designed for displaying numeric ID values.
 * Automatically converts numeric values (Integer, Long, etc.) to strings for display.
 */
public class NumericIdTextField extends TextField {

    public NumericIdTextField() {
        super();
        setReadOnly(true);
    }
}
