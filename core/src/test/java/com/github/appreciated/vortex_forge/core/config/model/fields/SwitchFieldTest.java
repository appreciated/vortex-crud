package com.github.appreciated.vortex_forge.core.config.model.fields;

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.html.NativeButton;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SwitchFieldTest {

    @Test
    void togglesValueUpdatesAriaCheckedAndRespectsReadOnlyAndDisabled() {
        SwitchField<Object, String, Object> field = SwitchField.<Object, String, Object>builder().build();

        SwitchField.SwitchComponent sw = (SwitchField.SwitchComponent) field.factory()
                .createComponent("t", "active", field, null);
        NativeButton btn = (NativeButton) sw.getChildren().findFirst().orElseThrow();

        assertEquals(Boolean.FALSE, sw.getValue());
        assertEquals("switch", btn.getElement().getAttribute("role"));
        assertEquals("false", btn.getElement().getAttribute("aria-checked"));

        // Click toggles true -> false
        ComponentUtil.fireEvent(btn, new ClickEvent<>(btn));
        assertEquals(Boolean.TRUE, sw.getValue());
        assertEquals("true", btn.getElement().getAttribute("aria-checked"));
        assertTrue(btn.hasClassName("vortex-switch-checked"));

        ComponentUtil.fireEvent(btn, new ClickEvent<>(btn));
        assertEquals(Boolean.FALSE, sw.getValue());
        assertEquals("false", btn.getElement().getAttribute("aria-checked"));
        assertFalse(btn.hasClassName("vortex-switch-checked"));

        // Programmatic setValue(true) and setValue(null)
        sw.setValue(true);
        assertEquals("true", btn.getElement().getAttribute("aria-checked"));
        sw.setValue(null);
        assertEquals("false", btn.getElement().getAttribute("aria-checked"));

        // Read-only ignores click
        sw.setReadOnly(true);
        assertEquals("true", btn.getElement().getAttribute("aria-readonly"));
        ComponentUtil.fireEvent(btn, new ClickEvent<>(btn));
        assertEquals("false", btn.getElement().getAttribute("aria-checked"));

        // Disabled ignores click
        sw.setReadOnly(false);
        sw.setEnabled(false);
        ComponentUtil.fireEvent(btn, new ClickEvent<>(btn));
        assertEquals("false", btn.getElement().getAttribute("aria-checked"));
    }
}
