package com.github.appreciated.vortex_forge.core.ui.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.CssImport;

/**
 * Adds keyboard operability (focusable via Tab, activated via Enter or Space) and button semantics
 * to card/list wrappers that act as clickable navigation or selection controls.
 */
@CssImport("./vortex-route-header.css")
public final class AccessibleClick {

    private AccessibleClick() {
    }

    public static void makeClickable(Component component, Runnable onActivate) {
        component.addClassName("vortex-clickable-card");
        component.getElement().setAttribute("tabindex", "0");
        component.getElement().setAttribute("role", "button");
        component.getElement().addEventListener("click", e -> onActivate.run());
        component.getElement().addEventListener("keydown", e -> onActivate.run())
                .setFilter("event.key === 'Enter' || event.key === ' '")
                .preventDefault();
    }
}
