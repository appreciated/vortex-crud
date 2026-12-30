package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

import com.vaadin.flow.component.html.Span;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStoreFieldNameResolver;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudForeignKeyResolutionStrategy;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.FormCreator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.ValidationException;
import jakarta.annotation.Nullable;

/**
 * Base implementation for dialog factories that render CRUD forms (single-form and multi-form).
 * Stateless factory: dependencies are retrieved from the context.
 */
public abstract class AbstractFormDialogFactory<ModelClass, FieldType, RepositoryType>
        implements VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Dialog create(@Nullable DialogPayload payload,
                         FormRouteProvider<ModelClass, FieldType, RepositoryType> form,
                         CollectionConfiguration<ModelClass, FieldType, RepositoryType> config,
                         VortexCrudDataStore<FieldType, ModelClass> dataStore,
                         VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                         OnStoreListener storeListener,
                         OnCancelListener onCancelListener) {

        VortexCrudDataStoreUtilStrategy dataStoreUtil = context.dataStoreUtil();
        FormCreator<ModelClass, FieldType, RepositoryType> formCreator = context.formCreator();

        Dialog dialog = instantiateDialog();

        Object entityId = resolveEntityId(payload);
        ModelClass recordById = dataStore.getRecordById(entityId);
        if (recordById == null) {
            recordById = dataStore.newInstance();
            applyPayloadBeforeBind(payload, recordById, dataStore, context);
        }

        ModelClass entity = recordById;
        boolean creating = dataStoreUtil.isNew(entity);
        FormRouteProvider<ModelClass, FieldType, RepositoryType> formRouteRenderer = creating ? form : form.forRecord(entity);
        boolean canSave = context.canWrite(formRouteRenderer, entity);
        Runnable saveUpdate = creating || !canSave ? null
                : dataStore.guardFormUpdate(entity, context.transactions(), () -> dataStore.updateRecordById(entity));

        if (creating) {
            dialog.setHeaderTitle(dialog.getTranslation("button.create.title"));
        } else {
            dialog.setHeaderTitle(dialog.getTranslation("button.edit.title"));
        }

        Binder<Object> binder = new Binder<>(Object.class);

        DataStoreConfig<ModelClass, FieldType, RepositoryType> tables = formRouteRenderer.dataStoreConfig();
        RepositoryType dataStoreKey = tables.factory();

        Component formContent;
        java.util.Map<FieldType, Component> components = new java.util.HashMap<>();
        if (formRouteRenderer instanceof MultiFormRoute<?, ?, ?>) {
            @SuppressWarnings("unchecked")
            MultiFormRoute<ModelClass, FieldType, RepositoryType> multiFormRoute =
                    (MultiFormRoute<ModelClass, FieldType, RepositoryType>) formRouteRenderer;

            Div formsContainer = new Div();
            for (FormRoute<ModelClass, FieldType, RepositoryType> childForm : multiFormRoute.forms()) {
                FormLayout childFormLayout = new FormLayout();
                childFormLayout.setMaxWidth("1000px");
                childFormLayout.setResponsiveSteps(
                        new FormLayout.ResponsiveStep("250px", 2, FormLayout.ResponsiveStep.LabelsPosition.TOP)
                );
                components.putAll(formCreator.bindAndAddToLayout(dataStoreKey, childForm.inheritRoles(formRouteRenderer), childForm.fields(), recordById,
                        context, tables, binder, childFormLayout));
                formsContainer.add(childFormLayout);
            }
            formContent = formsContainer;
        } else {
            FormLayout layout = new FormLayout();
            components.putAll(formCreator.bindAndAddToLayout(dataStoreKey, formRouteRenderer, formRouteRenderer.fields(), recordById,
                    context, tables, binder, layout));
            if (formRouteRenderer.contextFields() != null && !formRouteRenderer.contextFields().isEmpty()) {
                components.putAll(formCreator.bindAndAddToLayout(dataStoreKey, formRouteRenderer, formRouteRenderer.contextFields(), recordById,
                        context, tables, binder, layout));
            }
            if (formRouteRenderer instanceof FormRoute<?, ?, ?>) {
                @SuppressWarnings("unchecked")
                FormRoute<ModelClass, FieldType, RepositoryType> formRoute =
                        (FormRoute<ModelClass, FieldType, RepositoryType>) formRouteRenderer;
                if (formRoute.dynamicFields() != null) {
                    new com.github.appreciated.vortex_crud.core.ui.factories.form.DynamicFieldsRenderer<ModelClass, FieldType, RepositoryType>(!context.canWrite(formRouteRenderer, recordById))
                            .bindAndAddToLayout(formRoute.dynamicFields(), dataStoreKey, recordById, context, binder, layout);
                }
            }
            formContent = layout;
        }

        binder.setBean(recordById);
        if (formRouteRenderer instanceof FormRoute<?, ?, ?>) {
            @SuppressWarnings("unchecked")
            FormRoute<ModelClass, FieldType, RepositoryType> formRoute =
                    (FormRoute<ModelClass, FieldType, RepositoryType>) formRouteRenderer;
            if (formRoute.formLogic() != null) {
                formRoute.formLogic().init(binder, components, recordById, context);
            }
        }
        createFooter(payload, binder, recordById, dialog, storeListener, onCancelListener, context, dataStore, components,
                canSave, saveUpdate);

        if (!creating && formRouteRenderer.actions() != null) {
            var actions = new RouteHeaderBarWithSaveDeleteBack(false, false, null, null, null, null, new Span());
            actions.renderRecordActions(formRouteRenderer, recordById, context, () -> {
                dialog.close();
                storeListener.onStore();
            });
            dialog.add(actions);
        }
        dialog.add(formContent);
        return dialog;
    }

    @Nullable
    protected Object resolveEntityId(@Nullable DialogPayload payload) {
        if (payload instanceof EntityDialogPayload<?, ?> entityPayload) {
            return entityPayload.entityId();
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    protected void applyPayloadBeforeBind(@Nullable DialogPayload payload,
                                          ModelClass entity,
                                          VortexCrudDataStore<FieldType, ModelClass> dataStore,
                                          VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        if (payload instanceof EntityDialogPayload<?, ?> entityPayload) {
            ((EntityDialogPayload<ModelClass, FieldType>) entityPayload).applyBeforeBind(entity, dataStore, context);
        }
    }

    @SuppressWarnings("unchecked")
    protected void applyPayloadBeforeSave(@Nullable DialogPayload payload,
                                          ModelClass entity,
                                          VortexCrudDataStore<FieldType, ModelClass> dataStore,
                                          VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        if (payload instanceof EntityDialogPayload<?, ?> entityPayload) {
            ((EntityDialogPayload<ModelClass, FieldType>) entityPayload).applyBeforeSave(entity, dataStore, context);
        }
    }

    protected abstract Dialog instantiateDialog();

    private void createFooter(@Nullable DialogPayload payload, Binder<Object> binder, ModelClass entity, Dialog dialog,
                              OnStoreListener listener, OnCancelListener onCancelListener,
                              VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                              VortexCrudDataStore<FieldType, ModelClass> dataStore,
                              java.util.Map<FieldType, Component> components,
                              boolean canSave, Runnable saveUpdate) {

        Button cancelButton = new Button(dialog.getTranslation("button.cancel.title"), event -> {
            onCancelListener.onCancel();
            dialog.close();
        });
        addToFooter(dialog, cancelButton);
        if (!canSave) {
            return;
        }
        Button saveButton = new Button(dialog.getTranslation("button.save.title"), event -> {
            try {
                com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException.clearComponentErrors(components);
                binder.writeBean(entity);
                applyPayloadBeforeSave(payload, entity, dataStore, context);

                if (saveUpdate == null) {
                    dataStore.insertRecord(entity);
                } else {
                    saveUpdate.run();
                }
                dialog.close();
                listener.onStore();
            } catch (ValidationException e) {
                Notification notification = Notification.show(cancelButton.getTranslation("form.notification.failed-to-save", e.getMessage()));
                notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
            } catch (com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException e) {
                e.applyToComponents(components);
                e.show(dialog);
            }
        });
        saveButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        addToFooter(dialog, saveButton);
    }

    private void addToFooter(Dialog dialog, Component... components) {
        if (dialog instanceof DockedSideDialog docked) {
            docked.addFooterComponents(components);
        } else {
            dialog.getFooter().add(components);
        }
    }
}
