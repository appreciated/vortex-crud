package com.github.appreciated.vortex_forge.core.ui.icons;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class VortexIconSetTest {

    @Test
    void vaadinDefaultsProvidesEveryCoreIcon() {
        VortexIconSet defaults = VortexIconSet.vaadinDefaults();
        for (VortexIcon icon : VortexIcon.values()) {
            assertNotNull(defaults.create(icon), "Missing default icon for " + icon);
        }
    }

    @Test
    void withOverridesReplacesOnlySpecifiedIcons() {
        VortexIconSet custom = VortexIconSet.vaadinDefaults()
                .withOverrides(Map.of(VortexIcon.SEARCH, () -> new Span("custom-search")));

        Component search = custom.create(VortexIcon.SEARCH);
        assertInstanceOf(Span.class, search);
        assertNotNull(custom.create(VortexIcon.BELL));
    }
}
