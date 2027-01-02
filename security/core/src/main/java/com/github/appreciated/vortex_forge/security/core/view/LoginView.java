package com.github.appreciated.vortex_forge.security.core.view;

import org.springframework.security.authentication.DisabledException;
import com.github.appreciated.vortex_forge.security.core.service.PasswordAuthentication;
import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.login.LoginForm;
import com.vaadin.flow.component.login.LoginI18n;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.VaadinServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

@UsesI18nKeys({"button.login.title", "login.forgot-password", "login.username-required", "login.password-required", "login.error.title",
        "login.error.message", "login.failed", "login.successful", "login.approval-pending", "login.disabled", "button.sign-up.title"})
@Route(value = "login", registerAtStartup = false)
public class LoginView<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    private static final Logger log = LoggerFactory.getLogger(LoginView.class);
    private final LoginForm login = new LoginForm();
    private final IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> userManagement;
    private final PasswordAuthentication<ModelClass, FieldType, RepositoryType> authentication;

    public LoginView(
            VortexConfigService<ModelClass, FieldType, RepositoryType> configService,
            ReflectionService<FieldType> reflectionService,
            PasswordEncoder passwordEncoder
    ) {
        addClassName("login-view");
        setWidthFull();
        setMinHeight("100vh");
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);
        getStyle().set("box-sizing", "border-box");

        Application<ModelClass, FieldType, RepositoryType> configuration = configService.configuration();
        userManagement = configuration.identityAndAccessManagement();
        authentication = new PasswordAuthentication<>(userManagement, reflectionService, passwordEncoder);
        if (userManagement == null) {
            Notification.show("User management not configured").addThemeVariants(NotificationVariant.LUMO_ERROR);
            return;
        }

        login.setI18n(createLoginTexts());
        login.setForgotPasswordButtonVisible(false);

        login.addLoginListener(event -> {
            String username = event.getUsername();
            String password = event.getPassword();

            try {
                signIn(username, password);
            } catch (Exception e) {
                log.error("Login failed", e);
                login.setError(true);
                Notification.show(getTranslation("login.failed", e.getMessage())).addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });

        String applicationName = configuration.applicationName();
        String titleText = applicationName != null ? getTranslation(applicationName) : "";
        add(createHeader(titleText, configuration.applicationLogo()), login);

        if (userManagement.isSignUpEnabled()) {
            Button signUpButton = new Button(getTranslation("button.sign-up.title"), event -> UI.getCurrent().navigate(SignUpView.class));
            add(signUpButton);
        }
    }

    /** Builds the branding header above the login form; subclasses may override to customize it. */
    protected com.vaadin.flow.component.Component createHeader(String titleText, String logoPath) {
        H1 heading = new H1(titleText);
        heading.getStyle().set("margin", "0");
        if (logoPath != null && !logoPath.isBlank()) {
            Image logo = new Image(logoPath, titleText);
            logo.setWidth("44px");
            logo.setHeight("44px");
            logo.getStyle().set("border-radius", "10px").set("object-fit", "contain");
            HorizontalLayout header = new HorizontalLayout(logo, heading);
            header.setAlignItems(Alignment.CENTER);
            header.setSpacing(true);
            return header;
        }
        return heading;
    }

    protected LoginForm loginForm() {
        return login;
    }

    /** Fills the username and password inputs in the rendered {@link LoginForm} and clicks its submit button. */
    protected void submitCredentials(String username, String password) {
        login.getElement().executeJs(
                "const form = $0;"
                        + "const u = form.querySelector('input[name=\"username\"]');"
                        + "const p = form.querySelector('input[name=\"password\"]');"
                        + "if (u && p) {"
                        + "  u.value = $1; u.dispatchEvent(new Event('input', {bubbles:true})); u.dispatchEvent(new Event('change', {bubbles:true}));"
                        + "  p.value = $2; p.dispatchEvent(new Event('input', {bubbles:true})); p.dispatchEvent(new Event('change', {bubbles:true}));"
                        + "  const btn = form.querySelector('vaadin-button[theme~=\"submit\"], button[type=\"submit\"], [slot=\"submit\"]');"
                        + "  if (btn) btn.click();"
                        + "}",
                login.getElement(), username, password
        );
    }

    /** Signs the user in and opens the default route, or shows why that isn't possible. */
    protected void signIn(String username, String password) {
        UsernamePasswordAuthenticationToken authToken;
        try {
            authToken = authentication.authenticate(username, password).orElse(null);
        } catch (DisabledException e) {
            log.warn("Login rejected", e);
            login.setEnabled(true);
            Notification.show(getTranslation("login.disabled")).addThemeVariants(NotificationVariant.LUMO_ERROR);
            return;
        }
        if (authToken == null) {
            login.setError(true);
            return;
        }
        if (userManagement.availableRoles() != null && authToken.getAuthorities().isEmpty()) {
            login.setEnabled(true);
            Notification.show(getTranslation("login.approval-pending")).addThemeVariants(NotificationVariant.LUMO_WARNING);
            return;
        }
        setSecurityContextFor(authToken);
    }

    private LoginI18n createLoginTexts() {
        LoginI18n texts = LoginI18n.createDefault();
        LoginI18n.Form form = texts.getForm();
        form.setTitle(getTranslation("button.login.title"));
        form.setUsername(getTranslation(userManagement.username().label()));
        form.setPassword(getTranslation(userManagement.password().label()));
        form.setSubmit(getTranslation("button.login.title"));
        form.setForgotPassword(getTranslation("login.forgot-password"));
        LoginI18n.ErrorMessage error = texts.getErrorMessage();
        error.setTitle(getTranslation("login.error.title"));
        error.setMessage(getTranslation("login.error.message"));
        error.setUsername(getTranslation("login.username-required"));
        error.setPassword(getTranslation("login.password-required"));
        return texts;
    }

    private void setSecurityContextFor(Authentication userEntity) {
        SecurityContext securityContext = SecurityContextHolder.getContext();
        securityContext.setAuthentication(userEntity);

        // Save security context to session
        VaadinServletRequest request = VaadinServletRequest.getCurrent();
        if (request != null) {
            request.getHttpServletRequest().getSession()
                    .setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, securityContext);
        }

        Notification.show(getTranslation("login.successful")).addThemeVariants(NotificationVariant.LUMO_SUCCESS);

        getUI().ifPresent(ui -> {
            try {
                ui.navigate("");
            } catch (Exception e) {
                log.error("Navigation to root failed after login, staying on current page", e);
            }
        });
    }
}
