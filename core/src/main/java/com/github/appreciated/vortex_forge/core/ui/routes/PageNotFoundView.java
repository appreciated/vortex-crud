package com.github.appreciated.vortex_forge.core.ui.routes;

import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.AccessDeniedException;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.ErrorParameter;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.HasErrorParameter;
import com.vaadin.flow.router.NotFoundException;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.router.ParentLayout;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Shown for pages and records that don't exist, and for those the user may not open. It doesn't tell them apart, so that
 * nobody finds out what exists.
 */
@Tag("vortex-page-not-found")
@AnonymousAllowed
@ParentLayout(ProxyRouterLayout.class)
public class PageNotFoundView extends VerticalLayout implements HasErrorParameter<NotFoundException>, HasDynamicTitle {

    @Override
    public int setErrorParameter(BeforeEnterEvent event, ErrorParameter<NotFoundException> parameter) {
        show(this);
        return HttpServletResponse.SC_NOT_FOUND;
    }

    @Override
    public String getPageTitle() {
        return getTranslation("not-found.title");
    }

    static void show(VerticalLayout layout) {
        layout.removeAll();
        layout.addClassName("vortex-page-not-found");
        layout.setSizeFull();
        layout.setAlignItems(Alignment.CENTER);
        layout.setJustifyContentMode(JustifyContentMode.CENTER);
        Paragraph message = new Paragraph(layout.getTranslation("not-found.message"));
        message.getStyle().set("text-align", "center").set("max-width", "28rem");
        Button home = new Button(layout.getTranslation("not-found.home"), click -> layout.getUI().ifPresent(ui -> ui.navigate("")));
        home.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        // Only applications with a default route have a start page
        home.setVisible(RouteConfiguration.forApplicationScope().getRoute("").isPresent());
        layout.add(new H2(layout.getTranslation("not-found.title")), message, home);
    }

    @Tag("vortex-page-not-found")
    @AnonymousAllowed
    @ParentLayout(ProxyRouterLayout.class)
    public static class Forbidden extends VerticalLayout implements HasErrorParameter<AccessDeniedException>, HasDynamicTitle {

        @Override
        public int setErrorParameter(BeforeEnterEvent event, ErrorParameter<AccessDeniedException> parameter) {
            PageNotFoundView.show(this);
            return HttpServletResponse.SC_NOT_FOUND;
        }

        @Override
        public String getPageTitle() {
            return getTranslation("not-found.title");
        }
    }
}
