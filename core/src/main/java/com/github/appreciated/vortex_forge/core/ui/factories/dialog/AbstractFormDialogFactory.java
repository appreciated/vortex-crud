package com.github.appreciated.vortex_forge.core.ui.factories.dialog;

import com.github.appreciated.vortex_forge.core.ui.components.RecordHistoryDialog;
import com.github.appreciated.vortex_forge.core.ui.factories.route.form.FormRouteSupport;
import com.vaadin.flow.component.html.Span;
import com.github.appreciated.vortex_forge.core.ui.components.FormError;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_forge.core.ui.components.UnsavedChanges;
import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexForeignKeyResolutionStrategy;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.FormCreator;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ConnectionsOfNewRecord;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.popover.PopoverPosition;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.ValidationException;
import jakarta.annotation.Nullable;

/**
 * Base implementation for dialog factories that render CRUD forms (single-form and multi-form).
 * Stateless factory: dependencies are retrieved from the context.
 */
public abstract class AbstractFormDialogFactory<ModelClass, FieldType, RepositoryType>
        implements VortexDialogFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Dialog create(@Nullable DialogPayload payload,
                         FormRouteProvider<ModelClass, FieldType, RepositoryType> form,
                         CollectionConfiguration<ModelClass, FieldType, RepositoryType> config,
                         VortexDataStore<FieldType, ModelClass> dataStore,
                         VortexContext<ModelClass, FieldType, RepositoryType> context,
                         OnStoreListener storeListener,
                         OnCancelListener onCancelListener) {

        VortexDataStoreUtilStrategy dataStoreUtil = context.dataStoreUtil();
        FormCreator<ModelClass, FieldType, RepositoryType> formCreator = context.formCreator();

        Dialog dialog = instantiateDialog(context);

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
                FormRouteSupport.useResponsiveColumns(childFormLayout);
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
                    new com.github.appreciated.vortex_forge.core.ui.factories.form.DynamicFieldsRenderer<ModelClass, FieldType, RepositoryType>(!context.canWrite(formRouteRenderer, recordById))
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
        UnsavedChanges changes = new UnsavedChanges(formContent, unsaved -> {});
        if (canSave) {
            changes.track(binder);
            changes.guardNavigation();
            dialog.addDialogCloseActionListener(event -> changes.confirmClose(dialog::close));
            if (dialog instanceof DockedSideDialog docked) {
                docked.setCloseGuard(changes::confirmClose);
            }
        }
        FormError error = new FormError();
        dialog.add(error);
        createFooter(payload, binder, recordById, dialog, storeListener, onCancelListener, context, dataStore, components,
                canSave, saveUpdate, error, formContent, changes);

        if (!creating && formRouteRenderer.actions() != null) {
            var actions = new RouteHeaderBarWithSaveDeleteBack(false, false, null, null, null, null, new Span());
            actions.renderRecordActions(formRouteRenderer, recordById, context, () -> {
                changes.markSaved();
                dialog.close();
                storeListener.onStore();
            });
            dialog.add(actions);
            moveDangerousActionsToMenu(actions, dialog);
        }
        dialog.add(formContent);
        if (!creating) {
            RecordHistoryDialog.button(dialog, formRouteRenderer, recordById, context).ifPresent(history -> addToHeader(dialog, history));
        }
        return dialog;
    }

    /**
     * Actions with the error theme are rarely needed, and next to the input they are in the way. The menu also keeps an
     * action such as "Cancel appointment" apart from the button that only closes the form.
     */
    private void moveDangerousActionsToMenu(RouteHeaderBarWithSaveDeleteBack actions, Dialog dialog) {
        java.util.List<Component> dangerous = actions.getChildren()
                .filter(action -> action.isVisible() && action.getElement().getThemeList().contains("error"))
                .toList();
        if (!dangerous.isEmpty()) {
            Button menu = new Button(VaadinIcon.ELLIPSIS_DOTS_V.create());
            menu.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ICON);
            menu.addClassName("vortex-form-menu");
            menu.setAriaLabel(dialog.getTranslation("button.more-actions"));
            Div content = new Div();
            content.addClassName("vortex-form-menu-content");
            dangerous.forEach(content::add);
            Popover popover = new Popover(content);
            popover.setTarget(menu);
            popover.setPosition(PopoverPosition.BOTTOM_END);
            popover.setAriaLabel(dialog.getTranslation("button.more-actions"));
            popover.setAutofocus(true);
            Div header = new Div(menu, popover);
            header.addClassName("vortex-form-menu-header");
            addToHeader(dialog, header);
        }
        // An empty row would only leave a gap. It stays attached, because the actions use it to show messages
        boolean empty = actions.getChildren().noneMatch(action -> action instanceof Button && action.isVisible());
        actions.setVisible(!empty);
    }

    private static void addToHeader(Dialog dialog, Component component) {
        if (dialog instanceof DockedSideDialog docked) {
            docked.addHeaderComponents(component);
        } else {
            dialog.getHeader().add(component);
        }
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
                                          VortexDataStore<FieldType, ModelClass> dataStore,
                                          VortexContext<ModelClass, FieldType, RepositoryType> context) {
        if (payload instanceof EntityDialogPayload<?, ?> entityPayload) {
            ((EntityDialogPayload<ModelClass, FieldType>) entityPayload).applyBeforeBind(entity, dataStore, context);
        }
    }

    @SuppressWarnings("unchecked")
    protected void applyPayloadBeforeSave(@Nullable DialogPayload payload,
                                          ModelClass entity,
                                          VortexDataStore<FieldType, ModelClass> dataStore,
                                          VortexContext<ModelClass, FieldType, RepositoryType> context) {
        if (payload instanceof EntityDialogPayload<?, ?> entityPayload) {
            ((EntityDialogPayload<ModelClass, FieldType>) entityPayload).applyBeforeSave(entity, dataStore, context);
        }
    }

    protected Dialog instantiateDialog(VortexContext<ModelClass, FieldType, RepositoryType> context) {
        return instantiateDialog();
    }

    protected abstract Dialog instantiateDialog();

    private void createFooter(@Nullable DialogPayload payload, Binder<Object> binder, ModelClass entity, Dialog dialog,
                              OnStoreListener listener, OnCancelListener onCancelListener,
                              VortexContext<ModelClass, FieldType, RepositoryType> context,
                              VortexDataStore<FieldType, ModelClass> dataStore,
                              java.util.Map<FieldType, Component> components,
                              boolean canSave, Runnable saveUpdate, FormError error, Component formContent, UnsavedChanges changes) {

        Button cancelButton = new Button(dialog.getTranslation("button.cancel.title"), event -> {
            changes.markSaved();
            onCancelListener.onCancel();
            dialog.close();
        });
        addToFooter(dialog, cancelButton);
        if (!canSave) {
            return;
        }
        Button saveButton = new Button(dialog.getTranslation("button.save.title"), event -> {
            try {
                com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException.clearComponentErrors(components);
                error.clear();
                binder.writeBean(entity);
                applyPayloadBeforeSave(payload, entity, dataStore, context);

                if (saveUpdate == null) {
                    ConnectionsOfNewRecord.insert(dataStore, entity, formContent, context);
                } else {
                    saveUpdate.run();
                }
                changes.markSaved();
                dialog.close();
                listener.onStore();
            } catch (ValidationException e) {
                error.show(dialog.getTranslation("form.notification.invalid"));
            } catch (com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException e) {
                e.applyToComponents(components);
                error.show(e);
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
