package com.github.appreciated.vortex_crud.security.core.view;

import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContextProvider;
import com.github.appreciated.vortex_crud.core.ui.factories.form.FormCreator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValidation;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.ValidationException;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;

@UsesI18nKeys({"button.sign-up.title", "sign-up.login-instead", "sign-up.successful", "sign-up.failed",
        "sign-up.username-taken", "login.approval-pending", "login.username-required", "login.password-required"})
@AnonymousAllowed
@Route(value = "sign-up", registerAtStartup = false)
public class SignUpView<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    private static final Logger log = LoggerFactory.getLogger(SignUpView.class);

    public SignUpView(
            VortexCrudContextProvider contextProvider,
            PasswordEncoder passwordEncoder,
            VortexCrudTransactions transactions
    ) {
        VortexCrudContext<ModelClass, FieldType, RepositoryType> context = (VortexCrudContext<ModelClass, FieldType, RepositoryType>) contextProvider.getContext();
        VortexCrudConfigService<ModelClass, FieldType, RepositoryType> configService = context.configService();
        FormCreator<ModelClass, FieldType, RepositoryType> formCreator = context.formCreator();
        ReflectionService<FieldType> reflectionService = context.reflectionService();

        IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> config = configService.configuration().identityAndAccessManagement();

        if (config == null) {
            Notification.show("User management not configured").addThemeVariants(NotificationVariant.LUMO_ERROR);
            return;
        }

        addClassName("signup-view");
        setSizeFull();
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);

        VortexCrudDataStore<FieldType, Object> dataStore = (VortexCrudDataStore<FieldType, Object>) config.dataStoreInstance();
        Object entity = dataStore.newInstance();

        DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig = config.dataStoreConfig();

        Binder<Object> binder = new Binder<>(Object.class);
        binder.setBean(entity);

        FormLayout formLayout = new FormLayout();
        formLayout.setMaxWidth("500px");

        // Add all sign-up fields
        List<InternalFormElement<FieldType>> allFields = new java.util.ArrayList<>();

        // Add username and password fields from config
        if (config.username() != null) {
            allFields.add(config.username());
        }
        if (config.password() != null) {
            allFields.add(config.password());
        }

        // Add additional sign-up fields
        if (config.signUpFields() != null) {
            allFields.addAll(config.signUpFields());
        }

        Map<FieldType, Component> components = formCreator.bindAndAddPublicFieldsToLayout(
                config.dataStoreConfig().factory(),
                allFields,
                entity,
                context,
                dataStoreConfig,
                binder,
                formLayout
        );

        Button signUpButton = new Button(getTranslation("button.sign-up.title"), event -> {
            boolean usernameEntered = requireValue(components.get(config.username().field()), "login.username-required");
            boolean passwordEntered = requireValue(components.get(config.password().field()), "login.password-required");
            if (!usernameEntered || !passwordEntered) {
                return;
            }
            try {
                binder.writeBean(entity);

                FieldType usernameField = config.username().field();
                Object username = reflectionService.getValue(entity, usernameField);
                if (!dataStore.getRecordsFromTableWhereColumnEquals(usernameField, username, 0, 1).isEmpty()) {
                    showError(components.get(usernameField), "sign-up.username-taken");
                    return;
                }

                // Hash the password before saving
                FieldType passwordField = config.password().field();
                Object passwordValue = reflectionService.getValue(entity, passwordField);
                if (passwordValue != null) {
                    String hashedPassword = passwordEncoder.encode(passwordValue.toString());
                    reflectionService.setValue(entity, passwordField, hashedPassword);
                }

                if (config.signUpRole() == null) {
                    config.insertSignedUpUser(reflectionService, entity);
                } else {
                    transactions.executeWithoutResult(() -> config.insertSignedUpUser(reflectionService, entity));
                }
                boolean needsApproval = config.signUpRole() == null && config.availableRoles() != null;
                Notification.show(getTranslation(needsApproval ? "login.approval-pending" : "sign-up.successful")).addThemeVariants(NotificationVariant.LUMO_SUCCESS);
                UI.getCurrent().navigate("login");
            } catch (ValidationException e) {
                log.debug("Sign-up rejected by field validation, the fields show the errors", e);
            } catch (HookValidationException e) {
                Notification.show(e.getMessage(this)).addThemeVariants(NotificationVariant.LUMO_ERROR);
            } catch (Exception e) {
                log.error("Sign-up failed", e);
                Notification.show(getTranslation("sign-up.failed", e.getMessage())).addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        signUpButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        Button loginButton = new Button(getTranslation("sign-up.login-instead"), event ->
            UI.getCurrent().navigate("login")
        );
        loginButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        VerticalLayout wrapper = new VerticalLayout(
                new H1(getTranslation("button.sign-up.title")),
                formLayout,
                signUpButton,
                loginButton
        );
        wrapper.setMaxWidth("500px");
        wrapper.setAlignItems(Alignment.STRETCH);
        wrapper.setPadding(true);

        add(wrapper);
    }

    private boolean requireValue(Component component, String errorKey) {
        if (!((HasValue<?, ?>) component).isEmpty()) {
            return true;
        }
        showError(component, errorKey);
        return false;
    }

    private void showError(Component component, String errorKey) {
        HasValidation field = (HasValidation) component;
        field.setErrorMessage(getTranslation(errorKey));
        field.setInvalid(true);
    }
}
