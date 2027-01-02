package com.github.appreciated.vortex_forge.demo.resourceplanner;

import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.security.core.view.LoginView;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

/** Demo login page with one-click fast-login buttons for seeded accounts. Don't copy into production. */
public class DemoLoginView<ModelClass, FieldType, RepositoryType> extends LoginView<ModelClass, FieldType, RepositoryType> {

    private record DemoAccount(String username, String role) {}

    private record Tenant(String name, List<DemoAccount> accounts) {}

    private static final String PASSWORD = "password";

    private static final List<Tenant> TENANTS = List.of(
            new Tenant("Harbor Consulting", List.of(
                    new DemoAccount("max@mustermann.de", "Admin"),
                    new DemoAccount("manager@example.com", "Manager"),
                    new DemoAccount("staff1@example.com", "Staff"))),
            new Tenant("Lindenhof Physiotherapy", List.of(
                    new DemoAccount("admin@lindenhof.example", "Admin"),
                    new DemoAccount("staff@lindenhof.example", "Staff"))),
            new Tenant("Clipper Hair Studio", List.of(
                    new DemoAccount("admin@clipper.example", "Admin"),
                    new DemoAccount("staff@clipper.example", "Staff")))
    );

    public DemoLoginView(VortexConfigService<ModelClass, FieldType, RepositoryType> configService,
                         ReflectionService<FieldType> reflectionService, PasswordEncoder passwordEncoder) {
        super(configService, reflectionService, passwordEncoder);
        Span inviteNote = new Span(getTranslation("login.invite-only"));
        inviteNote.getStyle()
                .set("font-size", "0.85rem")
                .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))")
                .set("text-align", "center")
                .set("max-width", "360px");
        add(inviteNote, buildDemoAccountsBox());
    }

    private Div buildDemoAccountsBox() {
        Div box = new Div();
        box.getStyle()
                .set("width", "100%")
                .set("max-width", "360px")
                .set("padding", "14px 16px")
                .set("border-radius", "12px")
                .set("border", "1px solid var(--aura-border-color, var(--lumo-contrast-15pct, rgba(128,128,128,0.25)))")
                .set("background", "var(--aura-surface-color, var(--lumo-contrast-5pct, rgba(128,128,128,0.05)))")
                .set("box-sizing", "border-box");

        Span title = new Span("Demo accounts");
        title.getStyle().set("font-weight", "600").set("font-size", "0.95rem").set("display", "block");
        Span subtitle = new Span("Each company only sees its own data. Password for all accounts: " + PASSWORD);
        subtitle.getStyle().set("font-size", "0.8rem").set("color", "var(--lumo-secondary-text-color, gray)").set("display", "block").set("margin-bottom", "10px");

        VerticalLayout rows = new VerticalLayout();
        rows.setPadding(false);
        rows.setSpacing(false);
        rows.getStyle().set("gap", "8px");

        for (Tenant tenant : TENANTS) {
            H3 company = new H3(tenant.name());
            company.getStyle().set("margin", "8px 0 0").set("font-size", "0.85rem").set("font-weight", "600");
            rows.add(company);
            tenant.accounts().forEach(account -> rows.add(row(tenant, account)));
        }

        box.add(title, subtitle, rows);
        return box;
    }

    private HorizontalLayout row(Tenant tenant, DemoAccount account) {
        Span user = new Span(account.username());
        user.getStyle().set("font-size", "0.85rem");
        Span role = new Span(account.role());
        role.getStyle().set("font-size", "0.75rem").set("color", "var(--lumo-secondary-text-color, gray)");

        VerticalLayout info = new VerticalLayout(user, role);
        info.setPadding(false);
        info.setSpacing(false);

        Button login = new Button("Login", e -> submitCredentials(account.username(), PASSWORD));
        login.setAriaLabel("Login as " + account.role() + " of " + tenant.name());
        login.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_PRIMARY);

        HorizontalLayout row = new HorizontalLayout(info, login);
        row.setWidthFull();
        row.setAlignItems(Alignment.CENTER);
        row.setJustifyContentMode(JustifyContentMode.BETWEEN);
        return row;
    }
}
