package com.github.appreciated.vortex_forge.demo.resourceplanner;

import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.security.core.view.LoginView;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

/** Demo login page with one-click fast-login buttons for seeded accounts. Don't copy into production. */
public class DemoLoginView<ModelClass, FieldType, RepositoryType> extends LoginView<ModelClass, FieldType, RepositoryType> {

    private record DemoAccount(String username, String password, String roles) {}

    private static final List<DemoAccount> DEMO_ACCOUNTS = List.of(
            new DemoAccount("max@mustermann.de", "password", "Admin · Harbor Consulting"),
            new DemoAccount("manager@example.com", "password", "Manager · Harbor Consulting"),
            new DemoAccount("staff1@example.com", "password", "Staff · Harbor Consulting"),
            new DemoAccount("admin@lindenhof.example", "password", "Admin · Lindenhof Physiotherapy"),
            new DemoAccount("staff@lindenhof.example", "password", "Staff · Lindenhof Physiotherapy"),
            new DemoAccount("admin@clipper.example", "password", "Admin · Clipper Hair Studio"),
            new DemoAccount("staff@clipper.example", "password", "Staff · Clipper Hair Studio")
    );

    public DemoLoginView(VortexConfigService<ModelClass, FieldType, RepositoryType> configService,
                         ReflectionService<FieldType> reflectionService, PasswordEncoder passwordEncoder) {
        super(configService, reflectionService, passwordEncoder);
        add(buildDemoAccountsBox());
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
        Span subtitle = new Span("Password for all accounts: password");
        subtitle.getStyle().set("font-size", "0.8rem").set("color", "var(--lumo-secondary-text-color, gray)").set("display", "block").set("margin-bottom", "10px");

        VerticalLayout rows = new VerticalLayout();
        rows.setPadding(false);
        rows.setSpacing(false);
        rows.getStyle().set("gap", "8px");

        for (DemoAccount account : DEMO_ACCOUNTS) {
            Span user = new Span(account.username());
            user.getStyle().set("font-size", "0.85rem").set("font-weight", "500");
            Span roles = new Span(account.roles());
            roles.getStyle().set("font-size", "0.75rem").set("color", "var(--lumo-secondary-text-color, gray)");

            VerticalLayout info = new VerticalLayout(user, roles);
            info.setPadding(false);
            info.setSpacing(false);

            Button fastLogin = new Button("Login", e -> submitCredentials(account.username(), account.password()));
            fastLogin.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_PRIMARY);

            HorizontalLayout row = new HorizontalLayout(info, fastLogin);
            row.setWidthFull();
            row.setAlignItems(Alignment.CENTER);
            row.setJustifyContentMode(JustifyContentMode.BETWEEN);
            rows.add(row);
        }

        box.add(title, subtitle, rows);
        return box;
    }
}
