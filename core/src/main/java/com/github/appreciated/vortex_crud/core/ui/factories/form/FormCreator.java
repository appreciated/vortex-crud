package com.github.appreciated.vortex_crud.core.ui.factories.form;

import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.component.EntityComboBoxWrapper;
import com.github.appreciated.vortex_crud.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.security.PasswordHasher;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasHelper;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.data.binder.Binder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class FormCreator<ModelClass, FieldType, RepositoryType> {

    private final FormBuilder<ModelClass, FieldType, RepositoryType> formBuilder;
    private final DataBinder<ModelClass, FieldType, RepositoryType> dataBinder;
    private final VortexCrudRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker;
    private final PasswordHasher passwordHasher;

    @Autowired
    public FormCreator(FormBuilder<ModelClass, FieldType, RepositoryType> formBuilder,
                       DataBinder<ModelClass, FieldType, RepositoryType> dataBinder,
                       @Autowired(required = false) VortexCrudRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker,
                       @Autowired(required = false) PasswordHasher passwordHasher) {
        this.formBuilder = formBuilder;
        this.dataBinder = dataBinder;
        this.permissionChecker = permissionChecker;
        this.passwordHasher = passwordHasher;
    }

    public Map<FieldType, Component> bindAndAddToLayout(RepositoryType dataStoreKey,
                                   FormRouteProvider<ModelClass, FieldType, RepositoryType> routeRenderer,
                                   List<InternalFormElement<FieldType>> fieldsViewConfig,
                                   Object entity,
                                   VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                   DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
                                   Binder<Object> binder,
                                   FormLayout form) {
        return bindAndAddToLayout(dataStoreKey, routeRenderer, fieldsViewConfig, entity, context, dataStoreConfig, binder, form, permissionChecker);
    }

    /**
     * Shows every given field as editable, without checking roles. Only for forms that visitors use before they
     * have an account, such as sign-up.
     */
    public Map<FieldType, Component> bindAndAddPublicFieldsToLayout(RepositoryType dataStoreKey,
                                   List<InternalFormElement<FieldType>> fieldsViewConfig,
                                   Object entity,
                                   VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                   DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
                                   Binder<Object> binder,
                                   FormLayout form) {
        return bindAndAddToLayout(dataStoreKey, null, fieldsViewConfig, entity, context, dataStoreConfig, binder, form, null);
    }

    private Map<FieldType, Component> bindAndAddToLayout(RepositoryType dataStoreKey,
                                   FormRouteProvider<ModelClass, FieldType, RepositoryType> routeRenderer,
                                   List<InternalFormElement<FieldType>> fieldsViewConfig,
                                   Object entity,
                                   VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                   DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
                                   Binder<Object> binder,
                                   FormLayout form,
                                   VortexCrudRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker) {
        Map<FieldType, Field<ModelClass, FieldType, RepositoryType>> fieldsConfig = dataStoreConfig.fields();
        Map<FieldType, Component> createdComponents = new java.util.HashMap<>();

        // Iterate over the fields defined in the configuration
        for (InternalFormElement<FieldType> element : fieldsViewConfig) {
            if (!(element instanceof Collection)) {
                FieldType fieldName = element.field();
                Field<ModelClass, FieldType, RepositoryType> field = fieldsConfig.get(fieldName);
                if (field == null) {
                    throw new IllegalStateException("Field '" + fieldName + "' not found in the config under table '" + dataStoreKey + "'");
                }

                // Validate field type compatibility before creating components
                Class<?> modelFieldType = null;
                if (context.fieldTypeValidator() != null && entity != null) {
                    context.fieldTypeValidator().validateOrThrow(entity, fieldName, field);
                    modelFieldType = context.fieldTypeValidator().getFieldType(entity, fieldName);
                }

                // Check RBAC permissions first
                VortexCrudRbacPermissionChecker.FieldAccessLevel userFieldAccess = null;
                if (permissionChecker != null) {
                    userFieldAccess = permissionChecker.getUserFieldAccess(routeRenderer, field);
                    if (userFieldAccess == VortexCrudRbacPermissionChecker.FieldAccessLevel.NONE) {
                        continue;
                    }
                }

                Component component = formBuilder.createComponent(dataStoreKey, fieldName, field, context);
                createdComponents.put(fieldName, component);

                if (isUserPassword(context, dataStoreConfig, fieldName)) {
                    dataBinder.bindNewPassword(component, fieldName, field, entity, binder, context.reflectionService(),
                            Objects.requireNonNull(passwordHasher, "Forms with the user password need the security module"));
                    if (component instanceof HasHelper withHelper && context.reflectionService().getId(entity) != null) {
                        withHelper.setHelperText(component.getTranslation("form.password.keep-current"));
                    }
                } else {
                    dataBinder.bindComponent(component, fieldName, field, entity, binder, context.reflectionService(), modelFieldType);
                }

                // Apply RBAC field-level permissions AFTER binding
                if (permissionChecker != null && userFieldAccess != null) {
                    permissionChecker.applySecurityToComponent(component, userFieldAccess);
                }

                if (routeRenderer != null && component instanceof HasValue<?, ?> input && context.isReadOnly(routeRenderer, element)) {
                    input.setReadOnly(true);
                }

                formBuilder.addComponentToForm(component, element, form);
            } else {
                formBuilder.createAndAddCollectionToForm(routeRenderer, (Collection<ModelClass, FieldType, RepositoryType>) element, entity, context, form);
            }
        }
        createdComponents.forEach((fieldName, component) -> {
            if (fieldsConfig.get(fieldName) instanceof ReferenceField<ModelClass, FieldType, RepositoryType> reference && reference.dependsOn() != null
                    && createdComponents.get(reference.dependsOn()) instanceof HasValue<?, ?> other
                    && component instanceof EntityComboBoxWrapper<?, ?, ?>) {
                ((EntityComboBoxWrapper<ModelClass, FieldType, RepositoryType>) component).dependOn(other, reference.matching());
            }
        });
        return createdComponents;
    }

    private boolean isUserPassword(VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                   DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig, FieldType fieldName) {
        IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> users = context.configService().configuration().identityAndAccessManagement();
        return users != null && users.password() != null
                && fieldName.equals(users.password().field())
                && Objects.equals(dataStoreConfig.factory(), users.dataStoreConfig().factory());
    }
}
