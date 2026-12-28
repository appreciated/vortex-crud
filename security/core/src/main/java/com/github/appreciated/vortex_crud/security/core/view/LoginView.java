package com.github.appreciated.vortex_crud.security.core.view;

import org.springframework.security.authentication.DisabledException;
import com.github.appreciated.vortex_crud.security.core.service.PasswordAuthentication;
import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.login.LoginForm;
import com.vaadin.flow.component.login.LoginI18n;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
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
            VortexCrudConfigService<ModelClass, FieldType, RepositoryType> configService,
            ReflectionService<FieldType> reflectionService,
            PasswordEncoder passwordEncoder
    ) {
        addClassName("login-view");
        setSizeFull();
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);

        Application<ModelClass, FieldType, RepositoryType> configuration = configService.configuration();
        userManagement = configuration.identityAndAccessManagement();
        authentication = new PasswordAuthentication<>(userManagement, reflectionService, passwordEncoder);
        if (userManagement == null) {
            Notification.show("User management not configured").addThemeVariants(NotificationVariant.LUMO_ERROR);
            return;
        }

        login.setI18n(createLoginTexts());

        // Handle login event using vortex-crud pattern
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
        add(new H1(applicationName != null ? getTranslation(applicationName) : ""), login);

        if (userManagement.isSignUpEnabled()) {
            Button signUpButton = new Button(getTranslation("button.sign-up.title"), event -> UI.getCurrent().navigate(SignUpView.class));
            add(signUpButton);
        }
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

        // Use getUI() instead of getCurrent() for better reliability in async contexts
        getUI().ifPresent(ui -> {
            // Navigate after a small delay to ensure security context is fully propagated
            ui.access(() -> {
                try {
                    ui.navigate("/");
                } catch (Exception e) {
                    log.error("Navigation to root failed after login, staying on current page", e);
                    // If navigation fails, at least the user is logged in and can manually navigate
                }
            });
        });
    }
}
