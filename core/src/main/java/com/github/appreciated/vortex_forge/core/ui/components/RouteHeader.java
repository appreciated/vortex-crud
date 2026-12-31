package com.github.appreciated.vortex_forge.core.ui.components;

import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;

@CssImport("./vortex-route-header.css")
public class RouteHeader extends HorizontalLayout {
    public RouteHeader(RouteRenderer<?, ?, ?> config) {
        addClassName("vortex-route-header");
        H1 h1 = new H1(config.title() != null ? getTranslation(config.title()) : "");
        h1.addClassName("vortex-route-title");
        h1.getStyle().set("white-space", "nowrap");
        if (config.iconFactory() != null) {
            Component icon = config.iconFactory().get();
            icon.addClassName("vortex-route-header-icon");
            icon.getElement().setAttribute("aria-hidden", "true");
            add(icon);
        }
        add(h1);
        setAlignItems(Alignment.CENTER);
        setMinHeight("53px");
        getStyle()
                .set("box-sizing", "content-box")
                .set("flex-shrink", "0");
    }
}
