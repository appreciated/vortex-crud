package com.github.appreciated.vortex_crud.security.core.view;

import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContextProvider;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIconSet;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * View displayed when a user attempts to access a resource they don't have permission for.
 * Provides a user-friendly message and navigation options.
 * Can be used both as a regular route and as an error handler.
 */
@UsesI18nKeys({"access-denied.title", "access-denied.message", "access-denied.contact", "access-denied.insufficient-roles",
        "access-denied.read-only", "access-denied.back", "access-denied.home"})
@Route("access-denied")
@AnonymousAllowed
public class AccessDeniedView extends VerticalLayout implements BeforeEnterObserver, HasDynamicTitle {

    private final Paragraph messageDetails;

    public AccessDeniedView() {
        this((VortexCrudIconSet) null);
    }

    @Autowired
    public AccessDeniedView(@Autowired(required = false) VortexCrudContextProvider contextProvider) {
        this(contextProvider != null && contextProvider.getContext() != null
                ? contextProvider.getContext().iconSet()
                : VortexCrudIconSet.vaadinDefaults());
    }

    private AccessDeniedView(VortexCrudIconSet iconSet) {
        VortexCrudIconSet icons = iconSet != null ? iconSet : VortexCrudIconSet.vaadinDefaults();
        setSizeFull();
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);
        getStyle()
                .set("background", "var(--lumo-contrast-5pct)")
                .set("padding", "var(--lumo-space-l)");

        Component errorIcon = icons.create(VortexCrudIcon.ACCESS_DENIED);
        errorIcon.getElement().getStyle()
                .set("width", "80px")
                .set("height", "80px")
                .set("color", "var(--lumo-error-color)")
                .set("margin-bottom", "var(--lumo-space-m)");

        H1 title = new H1(getTranslation("access-denied.title"));
        title.getStyle()
                .set("margin", "0")
                .set("color", "var(--lumo-error-text-color)");

        Paragraph message = new Paragraph(
                getTranslation("access-denied.message")
        );
        message.getStyle()
                .set("font-size", "var(--lumo-font-size-l)")
                .set("color", "var(--lumo-secondary-text-color)")
                .set("margin-top", "var(--lumo-space-s)")
                .set("margin-bottom", "var(--lumo-space-xs)")
                .set("text-align", "center");

        messageDetails = new Paragraph(
                getTranslation("access-denied.contact")
        );
        messageDetails.getStyle()
                .set("font-size", "var(--lumo-font-size-m)")
                .set("color", "var(--lumo-tertiary-text-color)")
                .set("margin-top", "0")
                .set("margin-bottom", "var(--lumo-space-l)")
                .set("text-align", "center")
                .set("max-width", "500px");

        VerticalLayout buttonsLayout = new VerticalLayout();
        buttonsLayout.setSpacing(true);
        buttonsLayout.setPadding(false);
        buttonsLayout.setAlignItems(Alignment.CENTER);

        Button backButton = new Button(getTranslation("access-denied.back"), icons.create(VortexCrudIcon.BACK));
        backButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        backButton.addClickListener(e -> getUI().ifPresent(ui -> ui.getPage().getHistory().back()));

        Button homeButton = new Button(getTranslation("access-denied.home"), icons.create(VortexCrudIcon.HOME));
        homeButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        homeButton.addClickListener(e -> getUI().ifPresent(ui -> ui.navigate("")));

        buttonsLayout.add(backButton, homeButton);

        VerticalLayout contentLayout = new VerticalLayout();
        contentLayout.setAlignItems(Alignment.CENTER);
        contentLayout.setSpacing(false);
        contentLayout.setPadding(true);
        contentLayout.getStyle()
                .set("background", "var(--lumo-base-color)")
                .set("border-radius", "var(--lumo-border-radius-l)")
                .set("box-shadow", "var(--lumo-box-shadow-s)")
                .set("padding", "var(--lumo-space-xl)")
                .set("max-width", "600px");

        contentLayout.add(errorIcon, title, message, messageDetails, buttonsLayout);

        add(contentLayout);
    }

    @Override
    public String getPageTitle() {
        return getTranslation("access-denied.title");
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        event.getLocation().getQueryParameters().getSingleParameter("message")
                .ifPresent(msg -> messageDetails.setText(msg));

        event.getLocation().getQueryParameters().getSingleParameter("reason")
                .ifPresent(reason -> {
                    switch (reason.toLowerCase()) {
                        case "insufficient_roles":
                            messageDetails.setText(getTranslation("access-denied.insufficient-roles"));
                            break;
                        case "readonly":
                            messageDetails.setText(getTranslation("access-denied.read-only"));
                            break;
                        default:
                            break;
                    }
                });
    }
}