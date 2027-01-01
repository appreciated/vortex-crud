package com.github.appreciated.vortex_forge.core.ui.factories.form;

import com.github.appreciated.vortex_forge.core.ui.factories.route.form.FormRouteSupport;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.component.EntityComboBoxWrapper;
import com.github.appreciated.vortex_forge.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.security.PasswordHasher;
import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasHelper;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.details.DetailsVariant;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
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
    private final VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker;
    private final PasswordHasher passwordHasher;

    @Autowired
    public FormCreator(FormBuilder<ModelClass, FieldType, RepositoryType> formBuilder,
                       DataBinder<ModelClass, FieldType, RepositoryType> dataBinder,
                       @Autowired(required = false) VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker,
                       @Autowired(required = false) PasswordHasher passwordHasher) {
        this.formBuilder = formBuilder;
        this.dataBinder = dataBinder;
        this.permissionChecker = permissionChecker;
        this.passwordHasher = passwordHasher;
    }

    public DataBinder<ModelClass, FieldType, RepositoryType> dataBinder() {
        return dataBinder;
    }

    public Map<FieldType, Component> bindAndAddToLayout(RepositoryType dataStoreKey,
                                   FormRouteProvider<ModelClass, FieldType, RepositoryType> routeRenderer,
                                   List<InternalFormElement<FieldType>> fieldsViewConfig,
                                   Object entity,
                                   VortexContext<ModelClass, FieldType, RepositoryType> context,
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
                                   VortexContext<ModelClass, FieldType, RepositoryType> context,
                                   DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
                                   Binder<Object> binder,
                                   FormLayout form) {
        return bindAndAddToLayout(dataStoreKey, null, fieldsViewConfig, entity, context, dataStoreConfig, binder, form, null);
    }

    private Map<FieldType, Component> bindAndAddToLayout(RepositoryType dataStoreKey,
                                   FormRouteProvider<ModelClass, FieldType, RepositoryType> routeRenderer,
                                   List<InternalFormElement<FieldType>> fieldsViewConfig,
                                   Object entity,
                                   VortexContext<ModelClass, FieldType, RepositoryType> context,
                                   DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
                                   Binder<Object> binder,
                                   FormLayout form,
                                   VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker) {
        Map<FieldType, Field<ModelClass, FieldType, RepositoryType>> fieldsConfig = dataStoreConfig.fields();
        Map<FieldType, Component> createdComponents = new java.util.HashMap<>();

        addElementsToLayout(dataStoreKey, routeRenderer, fieldsViewConfig, entity, context, dataStoreConfig, binder, form, permissionChecker, fieldsConfig, createdComponents);
        createdComponents.forEach((fieldName, component) -> {
            if (fieldsConfig.get(fieldName) instanceof ReferenceField<ModelClass, FieldType, RepositoryType> reference && reference.dependsOn() != null
                    && createdComponents.get(reference.dependsOn()) instanceof HasValue<?, ?> other
                    && component instanceof EntityComboBoxWrapper<?, ?, ?>) {
                ((EntityComboBoxWrapper<ModelClass, FieldType, RepositoryType>) component).dependOn(other, reference.matching());
            }
        });
        return createdComponents;
    }

    private int addElementsToLayout(RepositoryType dataStoreKey,
                                    FormRouteProvider<ModelClass, FieldType, RepositoryType> routeRenderer,
                                    List<InternalFormElement<FieldType>> fieldsViewConfig,
                                    Object entity,
                                    VortexContext<ModelClass, FieldType, RepositoryType> context,
                                    DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
                                    Binder<Object> binder,
                                    FormLayout form,
                                    VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker,
                                    Map<FieldType, Field<ModelClass, FieldType, RepositoryType>> fieldsConfig,
                                    Map<FieldType, Component> createdComponents) {
        int addedCount = 0;
        for (InternalFormElement<FieldType> element : fieldsViewConfig) {
            if (element instanceof FormElement<?, ?, ?> hidden && hidden.onlyInHistory()) {
                continue;
            }
            if (element instanceof FormSection<FieldType> section) {
                FormLayout innerForm = new FormLayout();
                innerForm.setWidthFull();
                FormRouteSupport.useResponsiveColumns(innerForm);
                int sectionChildren = addElementsToLayout(dataStoreKey, routeRenderer, section.elements(),
                        entity, context, dataStoreConfig, binder, innerForm, permissionChecker, fieldsConfig, createdComponents);
                if (sectionChildren == 0) {
                    continue;
                }
                Component wrapper = createSectionWrapper(section, innerForm);
                form.add(wrapper);
                form.setColspan(wrapper, Math.max(2, section.span()));
                addedCount++;
            } else if (!(element instanceof Collection)) {
                FieldType fieldName = element.field();
                Field<ModelClass, FieldType, RepositoryType> field = fieldsConfig.get(fieldName);
                if (field == null) {
                    throw new IllegalStateException("Field '" + fieldName + "' not found in the config under table '" + dataStoreKey + "'");
                }

                Class<?> modelFieldType = null;
                if (context.fieldTypeValidator() != null && entity != null) {
                    context.fieldTypeValidator().validateOrThrow(entity, fieldName, field);
                    modelFieldType = context.fieldTypeValidator().getFieldType(entity, fieldName);
                }

                VortexRbacPermissionChecker.FieldAccessLevel userFieldAccess = null;
                if (permissionChecker != null) {
                    userFieldAccess = permissionChecker.getUserFieldAccess(routeRenderer, field);
                    if (userFieldAccess == VortexRbacPermissionChecker.FieldAccessLevel.NONE) {
                        continue;
                    }
                }

                Component component = formBuilder.createComponent(dataStoreKey, fieldName, field, context);
                createdComponents.put(fieldName, component);
                if (routeRenderer != null && element instanceof FormElement<?, ?, ?> withForm && withForm.createForm() != null
                        && component instanceof EntityComboBoxWrapper<?, ?, ?> && context.canWrite(withForm.createForm())) {
                    ((EntityComboBoxWrapper<ModelClass, FieldType, RepositoryType>) component)
                            .allowCreating(((FormElement<ModelClass, FieldType, RepositoryType>) element).createForm(), context);
                }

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
                addedCount++;
            } else {
                formBuilder.createAndAddCollectionToForm(routeRenderer, (Collection<ModelClass, FieldType, RepositoryType>) element, entity, context, form);
                addedCount++;
            }
        }
        return addedCount;
    }

    private Component createSectionWrapper(FormSection<FieldType> section, FormLayout innerForm) {
        if (section.collapsible()) {
            Div body = new Div();
            body.setWidthFull();
            if (section.description() != null && !section.description().isBlank()) {
                Span desc = new Span(body.getTranslation(section.description()));
                desc.addClassName("vortex-form-section-description");
                body.add(desc);
            }
            body.add(innerForm);
            H4 title = new H4(body.getTranslation(section.title()));
            title.addClassName("vortex-form-section-title");
            Details details = new Details(title, body);
            details.addThemeVariants(DetailsVariant.REVERSE);
            details.setOpened(section.opened());
            details.setWidthFull();
            details.addClassNames("vortex-form-section", "vortex-form-section--collapsible");
            return details;
        }
        Div wrapper = new Div();
        wrapper.addClassName("vortex-form-section");
        Div header = new Div();
        header.addClassName("vortex-form-section-header");
        H4 title = new H4(wrapper.getTranslation(section.title()));
        title.addClassName("vortex-form-section-title");
        header.add(title);
        if (section.description() != null && !section.description().isBlank()) {
            Span desc = new Span(wrapper.getTranslation(section.description()));
            desc.addClassName("vortex-form-section-description");
            header.add(desc);
        }
        wrapper.add(header, innerForm);
        return wrapper;
    }

    private boolean isUserPassword(VortexContext<ModelClass, FieldType, RepositoryType> context,
                                   DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig, FieldType fieldName) {
        IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> users = context.configService().configuration().identityAndAccessManagement();
        return users != null && users.password() != null
                && fieldName.equals(users.password().field())
                && Objects.equals(dataStoreConfig.factory(), users.dataStoreConfig().factory());
    }
}
