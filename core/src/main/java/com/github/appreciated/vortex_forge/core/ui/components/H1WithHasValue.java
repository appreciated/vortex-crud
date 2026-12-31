package com.github.appreciated.vortex_forge.core.ui.components;

import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.shared.Registration;

@CssImport("./vortex-route-header.css")
public class H1WithHasValue extends H1 implements HasValue<HasValue.ValueChangeEvent<String>, String> {

    public H1WithHasValue() {
        addClassName("vortex-route-title");
    }

    @Override
    public void setValue(String value) {
        setText(value);
    }

    @Override
    public String getValue() {
        return getText();
    }

    @Override
    public void setReadOnly(boolean readOnly) {
    }

    @Override
    public boolean isReadOnly() {
        return true;
    }

    @Override
    public void setRequiredIndicatorVisible(boolean requiredIndicatorVisible) {
    }

    @Override
    public boolean isRequiredIndicatorVisible() {
        return false;
    }

    @Override
    public Registration addValueChangeListener(ValueChangeListener listener) {
        return null;
    }
}
