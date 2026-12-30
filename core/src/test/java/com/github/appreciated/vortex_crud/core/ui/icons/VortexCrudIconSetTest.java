package com.github.appreciated.vortex_crud.core.ui.icons;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class VortexCrudIconSetTest {

    @Test
    void vaadinDefaultsProvidesEveryCoreIcon() {
        VortexCrudIconSet defaults = VortexCrudIconSet.vaadinDefaults();
        for (VortexCrudIcon icon : VortexCrudIcon.values()) {
            assertNotNull(defaults.create(icon), "Missing default icon for " + icon);
        }
    }

    @Test
    void withOverridesReplacesOnlySpecifiedIcons() {
        VortexCrudIconSet custom = VortexCrudIconSet.vaadinDefaults()
                .withOverrides(Map.of(VortexCrudIcon.SEARCH, () -> new Span("custom-search")));

        Component search = custom.create(VortexCrudIcon.SEARCH);
        assertInstanceOf(Span.class, search);
        assertNotNull(custom.create(VortexCrudIcon.BELL));
    }
}
