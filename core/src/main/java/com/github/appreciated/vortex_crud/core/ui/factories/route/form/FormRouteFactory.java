package com.github.appreciated.vortex_crud.core.ui.factories.route.form;

import com.vaadin.flow.router.NotFoundException;
import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.components.H1WithHasValue;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.factories.form.DynamicFieldsRenderer;
import com.github.appreciated.vortex_crud.core.ui.factories.form.FormCreator;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Aside;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.ValidationException;
import jakarta.annotation.Nullable;

/**
 * Default implementation of the {@link VortexCrudRouteFactory} interface.
 * This class handles rendering entity details in a form layout and provides functionalities
 * such as saving and deleting entities.
 */

@CssImport("./vortex-side-panel.css")
public class FormRouteFactory<ModelClass, FieldType, RepositoryType> implements VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
            VortexCrudPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting
    ) {
        @SuppressWarnings("unchecked")
        FormRouteProvider<ModelClass, FieldType, RepositoryType> routeProvider =
                (FormRouteProvider<ModelClass, FieldType, RepositoryType>) VortexCrudRouteFactory.requireRoute(
                        routeResolver.getRouteForIndex(currentPathIndex), FormRouteProvider.class, this);

        assert detailRouteSetting != null;
        return getForm(context, routeResolver, detailRouteSetting.isWrapped(), detailRouteSetting.isHeaderHidden(), detailRouteSetting.isCreationMode(), routeProvider.isDeleteButtonHidden(), routeProvider);
    }

    public VerticalLayout getForm(VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                  VortexCrudPathToRouteResolver routeResolver,
                                  boolean isWrapped,
                                  boolean isHeaderHidden,
                                  boolean creationMode,
                                  boolean isDeleteButtonHidden,
                                  FormRouteProvider<ModelClass, FieldType, RepositoryType> routeRenderer) {
        FormRouteSupport.GuardedFormLayout layout = new FormRouteSupport.GuardedFormLayout();
        layout.setPadding(false);
        FormLayout form = new FormLayout();
        form.setMaxWidth("1000px");
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("250px", 2, FormLayout.ResponsiveStep.LabelsPosition.TOP));
        String title = routeRenderer.title();
        String prefix = !isWrapped ? (title != null ? layout.getTranslation(title) : "") + " / " : "";

        ReflectionService<FieldType> reflectionService = context.reflectionService();
        FormCreator<ModelClass, FieldType, RepositoryType> formCreator = context.formCreator();

        H1WithHasValue titleComponent = new H1WithHasValue();
        Binder<Object> binder = new Binder<>(Object.class);
        if (!creationMode) {
            binder.bindReadOnly(
                    titleComponent,
                    entity1 -> prefix + reflectionService.getString(entity1, routeRenderer.titleField())
            );
        } else {
            titleComponent.setText(titleComponent.getTranslation("button.create.title"));
        }

        DataStoreConfig<ModelClass, FieldType, RepositoryType> tables = routeRenderer.dataStoreConfig();
        RepositoryType table = tables.factory();
        VortexCrudDataStore<FieldType, ModelClass> dataStore = tables.dataStoreInstance();

        ModelClass entity;
        if (creationMode) {
            entity = dataStore.newInstance();
        } else if (routeRenderer instanceof SingleFormRoute) {
            // Root entry mode: fetch by filter instead of URL path ID
            SingleFormRoute<ModelClass, FieldType, RepositoryType> singleFormRoute =
                (SingleFormRoute<ModelClass, FieldType, RepositoryType>) routeRenderer;
            FieldType filterField = singleFormRoute.entityFilterField();
            Object filterValue = singleFormRoute.entityFilterValueProvider().get();

            java.util.List<ModelClass> results = dataStore.getRecordsFromTableWhereColumnEquals(
                filterField, filterValue, 0, 1);

            if (results.isEmpty()) {
                throw new IllegalStateException(
                    "No entity found for filter field: " + filterField +
                    " with value: " + filterValue);
            }
            entity = results.get(0);  // Take first result
        } else {
            // Traditional mode: fetch by ID from URL path
            entity = dataStore.getRecordById(routeResolver.getRecordId());
            if (entity == null) {
                throw new NotFoundException();
            }
        }

        FormRouteProvider<ModelClass, FieldType, RepositoryType> recordForm = creationMode ? routeRenderer : routeRenderer.forRecord(entity);
        boolean hasWriteAccess = context.canWrite(recordForm, entity);
        Runnable saveUpdate = creationMode || !hasWriteAccess ? null
                : dataStore.guardFormUpdate(entity, context.transactions(), () -> dataStore.updateRecord(entity));
        java.util.Map<FieldType, Component> components = new java.util.HashMap<>(
                formCreator.bindAndAddToLayout(table, recordForm, recordForm.fields(), entity, context, tables, binder, form));

        java.util.List<InternalFormElement<FieldType>> contextElements = recordForm.contextFields();
        boolean hasContextColumn = contextElements != null && !contextElements.isEmpty();
        FormLayout contextForm = null;
        if (hasContextColumn) {
            contextForm = new FormLayout();
            contextForm.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1, FormLayout.ResponsiveStep.LabelsPosition.TOP));
            components.putAll(formCreator.bindAndAddToLayout(table, recordForm, contextElements, entity, context, tables, binder, contextForm));
        }

        binder.setBean(entity);
        layout.trackChanges(binder, hasWriteAccess);

        if (recordForm instanceof FormRoute) {
            FormRoute<ModelClass, FieldType, RepositoryType> formRoute = (FormRoute<ModelClass, FieldType, RepositoryType>) recordForm;
            if (formRoute.dynamicFields() != null) {
                new DynamicFieldsRenderer<ModelClass, FieldType, RepositoryType>(!context.canWrite(recordForm, entity))
                        .bindAndAddToLayout(formRoute.dynamicFields(), table, entity, context, binder, form);
                form.getChildren()
                        .filter(c -> c.hasClassName("vortex-comments-section"))
                        .toList()
                        .forEach(c -> {
                            int span = form.getColspan(c);
                            form.remove(c);
                            form.add(c);
                            form.setColspan(c, span);
                        });
            }
            if (formRoute.formLogic() != null) {
                formRoute.formLogic().init(binder, components, entity, context);
            }
        }

        ComponentEventListener<ClickEvent<Button>> onSave = event -> {
            try {
                com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException.clearComponentErrors(components);
                binder.writeBean(entity);
                if (recordForm instanceof FormRoute<ModelClass, FieldType, RepositoryType> fr && fr.formValidators() != null) {
                    for (var validator : fr.formValidators()) {
                        validator.validate(entity, context.reflectionService());
                    }
                }
                if (!creationMode) {
                    saveUpdate.run();
                    binder.setBean(entity);
                } else {
                    Object o = dataStore.insertRecord(entity);
                    binder.setBean(dataStore.getRecordById(o));
                }
                layout.markClean();
                Notification notification = Notification.show(layout.getTranslation("form.notification.successfully-saved"));
                notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
                UI.getCurrent().getPage().getHistory().back();
            } catch (ValidationException e) {
                Notification notification = Notification.show(layout.getTranslation("form.notification.failed-to-save", e.getMessage()));
                notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
            } catch (com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException e) {
                e.applyToComponents(components);
                e.show(layout);
            }
        };

        ComponentEventListener<ClickEvent<Button>> onDelete = event -> FormRouteSupport.confirmDelete(layout, () -> {
            try {
                dataStore.deleteRecord(entity);
            } catch (com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException e) {
                e.show(layout);
                return;
            }
            layout.markClean();
            Notification.show(layout.getTranslation("form.notification.successfully-deleted"));
            UI.getCurrent().getPage().getHistory().back();
        });

        ComponentEventListener<ClickEvent<Button>> onBack = event -> layout.confirmLeave(() -> UI.getCurrent().getPage().getHistory().back());

        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(
                isWrapped,
                creationMode && hasWriteAccess,
                hasWriteAccess ? onSave : null,
                null,
                hasWriteAccess && !isDeleteButtonHidden ? onDelete : null,
                onBack,
                titleComponent,
                context.iconSet()
        );
        String contentMaxWidth = hasContextColumn ? "1360px" : "1000px";
        headerBar.setMaxWidth(contentMaxWidth);
        headerBar.addComponentAtIndex(headerBar.indexOf(titleComponent) + 1, layout.unsavedBadge());
        if (!creationMode) {
            headerBar.renderRecordActions(recordForm, entity, context, () -> UI.getCurrent().getPage().reload());
        }
        if (!isHeaderHidden) {
            layout.add(headerBar);
        }
        if (recordForm instanceof FormRoute<?, ?, ?> fr && fr.helpText() != null && !fr.helpText().isBlank()) {
            com.vaadin.flow.component.html.Div helpBanner = new com.vaadin.flow.component.html.Div(layout.getTranslation(fr.helpText()));
            helpBanner.addClassName("vortex-form-help-banner");
            helpBanner.setMaxWidth(contentMaxWidth);
            helpBanner.setWidthFull();
            helpBanner.getStyle()
                    .set("padding", "var(--vaadin-padding-s, 10px) var(--vaadin-padding-m, 14px)")
                    .set("border-inline-start", "3px solid var(--aura-accent-text-color, var(--lumo-primary-color))")
                    .set("background", "var(--vaadin-background-container, var(--lumo-contrast-5pct))")
                    .set("border-radius", "var(--vaadin-radius-m, 8px)")
                    .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))")
                    .set("font-size", "var(--aura-font-size-s, 0.875rem)")
                    .set("box-sizing", "border-box");
            layout.add(helpBanner);
        }
        if (hasContextColumn) {
            Div mainCol = new Div(form);
            mainCol.addClassName("vortex-form-main-column");
            Aside contextCol = new Aside(contextForm);
            contextCol.addClassName("vortex-form-context-column");
            Div twoColumn = new Div(mainCol, contextCol);
            twoColumn.addClassName("vortex-form-two-column");
            layout.add(twoColumn);
        } else {
            layout.add(form);
        }
        layout.setPadding(true);
        return layout;
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
