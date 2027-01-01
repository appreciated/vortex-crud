package com.github.appreciated.vortex_forge.core.ui.factories.route.form;

import com.github.appreciated.vortex_forge.core.ui.components.RecordHistoryDialog;
import com.vaadin.flow.router.NotFoundException;
import com.github.appreciated.vortex_forge.core.ui.components.FormError;
import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.config.model.MultiFormRoute;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.components.H1WithHasValue;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_forge.core.ui.factories.form.FormCreator;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ConnectionsOfNewRecord;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.ValidationException;
import jakarta.annotation.Nullable;

public class MultiFormRouteFactory<ModelClass, FieldType, RepositoryType> implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
             VortexPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting
    ) {
        @SuppressWarnings("unchecked")
        MultiFormRoute<ModelClass, FieldType, RepositoryType> routeProvider =
                (MultiFormRoute<ModelClass, FieldType, RepositoryType>) VortexRouteFactory.requireRoute(
                        routeResolver.getRouteForIndex(currentPathIndex), MultiFormRoute.class, this);

        assert detailRouteSetting != null;
        return getForm(context, routeResolver, detailRouteSetting.isWrapped(), detailRouteSetting.isHeaderHidden(), detailRouteSetting.isCreationMode(), routeProvider.isDeleteButtonHidden(), routeProvider);
    }

    public VerticalLayout getForm(VortexContext<ModelClass, FieldType, RepositoryType> context,
                                   VortexPathToRouteResolver routeResolver,
                                  boolean isWrapped,
                                  boolean isHeaderHidden,
                                  boolean creationMode,
                                  boolean isDeleteButtonHidden,
                                  MultiFormRoute<ModelClass, FieldType, RepositoryType> routeRenderer) {
        FormRouteSupport.GuardedFormLayout layout = new FormRouteSupport.GuardedFormLayout();
        layout.setPadding(false);

        ReflectionService<FieldType> reflectionService = context.reflectionService();
        FormCreator<ModelClass, FieldType, RepositoryType> formCreator = context.formCreator();

        String title = routeRenderer.title();
        String prefix = !isWrapped ? (title != null ? layout.getTranslation(title) : "") + " / " : "";

        H1WithHasValue titleComponent = new H1WithHasValue();
        Binder<Object> binder = new Binder<>(Object.class);

        if (!creationMode) {
            // Use titleField from multi-form config, or fall back to first form's titleField
            FieldType titleField = routeRenderer.titleField();
            if (titleField == null && !routeRenderer.forms().isEmpty()) {
                titleField = routeRenderer.forms().get(0).titleField();
            }
            if (titleField != null) {
                FieldType finalTitleField = titleField;
                binder.bindReadOnly(
                        titleComponent,
                        entity1 -> prefix + reflectionService.getString(entity1, finalTitleField)
                );
            }
        } else {
            titleComponent.setText(titleComponent.getTranslation("button.create.title"));
        }

        DataStoreConfig<ModelClass, FieldType, RepositoryType> tables = routeRenderer.dataStoreConfig();
        RepositoryType table = tables.factory();
        VortexDataStore<FieldType, ModelClass> dataStore = tables.dataStoreInstance();

        ModelClass entity;
        if (creationMode) {
            entity = dataStore.newInstance();
        } else {
            // Traditional mode: fetch by ID from URL path
            entity = dataStore.getRecordById(routeResolver.getRecordId());
            if (entity == null) {
                throw new NotFoundException();
            }
        }

        boolean hasWriteAccess = context.canWrite(routeRenderer, entity);
        Runnable saveUpdate = creationMode || !hasWriteAccess ? null
                : dataStore.guardFormUpdate(entity, context.transactions(), () -> dataStore.updateRecord(entity));
        Div Forms = new Div();
        java.util.Map<FieldType, Component> components = new java.util.HashMap<>();
        for (com.github.appreciated.vortex_forge.core.config.model.FormRoute<ModelClass, FieldType, RepositoryType> child : routeRenderer.forms()) {
            com.vaadin.flow.component.formlayout.FormLayout childFormLayout = new com.vaadin.flow.component.formlayout.FormLayout();
            childFormLayout.setMaxWidth("1000px");
            FormRouteSupport.useResponsiveColumns(childFormLayout);
            components.putAll(formCreator.bindAndAddToLayout(table, child.inheritRoles(routeRenderer), child.fields(), entity, context, tables, binder, childFormLayout));
            Forms.add(childFormLayout);
        }

        binder.setBean(entity);
        layout.trackChanges(binder, hasWriteAccess);

        FormError error = new FormError();
        ComponentEventListener<ClickEvent<Button>> onSave = event -> {
            try {
                com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException.clearComponentErrors(components);
                error.clear();
                binder.writeBean(entity);
                if (!creationMode) {
                    saveUpdate.run();
                    binder.setBean(entity);
                } else {
                    Object o = ConnectionsOfNewRecord.insert(dataStore, entity, layout, context);
                    binder.setBean(dataStore.getRecordById(o));
                }
                layout.markClean();
                Notification notification = Notification.show(layout.getTranslation("form.notification.successfully-saved"));
                notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
                UI.getCurrent().getPage().getHistory().back();
            } catch (ValidationException e) {
                error.show(layout.getTranslation("form.notification.failed-to-save", e.getMessage()));
            } catch (com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException e) {
                e.applyToComponents(components);
                error.show(e);
            }
        };

        ComponentEventListener<ClickEvent<Button>> onDelete = event -> FormRouteSupport.confirmDelete(layout, dataStore.hasTrash(), () -> {
            try {
                dataStore.deleteRecord(entity);
            } catch (com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException e) {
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
        headerBar.setMaxWidth("1000px");
        headerBar.addComponentAtIndex(headerBar.indexOf(titleComponent) + 1, layout.unsavedBadge());
        if (!creationMode) {
            RecordHistoryDialog.button(layout, routeRenderer, entity, context).ifPresent(headerBar::add);
        }
        if (!isHeaderHidden) {
            layout.add(headerBar);
        }
        layout.add(error);
        layout.add(Forms);
        layout.setPadding(true);
        return layout;
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
