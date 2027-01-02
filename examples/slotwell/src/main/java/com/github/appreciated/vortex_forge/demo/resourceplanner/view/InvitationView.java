package com.github.appreciated.vortex_forge.demo.resourceplanner.view;

import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.CompanyRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.InvitationRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.CurrentCompany;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.Team;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

/** Opened with the link in an invitation. Whoever has no account yet chooses a password here. */
@Route("invitation")
@AnonymousAllowed
public class InvitationView extends VerticalLayout implements BeforeEnterObserver, HasDynamicTitle {
    private final Team team;
    private final CurrentCompany companies;
    private CompanyRecord company;

    public InvitationView(Team team, CurrentCompany companies) {
        this.team = team;
        this.companies = companies;
        setWidth(null);
        addClassNames("slotwell-booking", "slotwell-invitation");
    }

    @Override
    public String getPageTitle() {
        return getTranslation("invitation.title");
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        String token = event.getLocation().getQueryParameters().getSingleParameter("token").orElse("");
        team.invitation(token).ifPresentOrElse(invitation -> showChoice(token, invitation), this::showExpired);
    }

    private void showChoice(String token, InvitationRecord invitation) {
        company = companies.callFor(invitation.getCompanyId(), companies::current);
        boolean hasAccount = team.hasAccount(invitation);
        var email = new EmailField(getTranslation("route.invitations.labels.email"));
        email.setValue(invitation.getEmail());
        email.setReadOnly(true);
        email.setWidthFull();
        var password = new PasswordField(getTranslation("invitation.password"));
        password.setHelperText(getTranslation("invitation.password.helper"));
        password.getElement().setAttribute("autocomplete", "new-password");
        password.setWidthFull();
        password.setVisible(!hasAccount);
        var accept = new Button(getTranslation(hasAccount ? "invitation.join" : "invitation.create"), event -> {
            if (!hasAccount && !Team.isAcceptable(password.getValue())) {
                password.setErrorMessage(getTranslation("invitation.errors.password"));
                password.setInvalid(true);
                return;
            }
            try {
                if (team.accept(token, password.getValue())) {
                    show(getTranslation("invitation.accepted", company.getName()), getTranslation(hasAccount ? "invitation.accepted.switch" : "invitation.accepted.sign-in"),
                            new Anchor("login", getTranslation("button.login.title")));
                } else {
                    showExpired();
                }
            } catch (HookValidationException rejected) {
                rejected.show(this);
            }
        });
        accept.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        show(getPageTitle(), getTranslation(hasAccount ? "invitation.text.join" : "invitation.text", company.getName()), email, password, accept);
    }

    private void showExpired() {
        show(getTranslation("invitation.expired"), getTranslation("invitation.expired.text"));
    }

    private void show(String title, String text, Component... content) {
        removeAll();
        add(BookingView.brand(company == null ? "Slotwell" : company.getName()), new H1(title), new Paragraph(text));
        add(content);
    }
}
