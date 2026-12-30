package com.github.appreciated.vortex_crud.core.ui;

import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.DynamicFieldsRenderer;
import com.github.appreciated.vortex_crud.core.ui.factories.form.FormCreator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Aside;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.ValidationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Lightweight embedding helpers for rendering generated CRUD forms and grids inside regular
 * Vaadin views, tabs, or dialogs without routing through {@code InternalDynamicRoute}.
 * <p>
 * All writes continue to flow through {@link VortexCrudDataStore}, enforcing hooks, workflows,
 * and permissions identically to full-page routes.
 */
public final class VortexCrudEmbed {

    private VortexCrudEmbed() {
    }

    /**
     * Renders a configured {@link FormRoute} as a self-contained component.
     *
     * @param formRoute configured form route (must have its {@link DataStoreConfig} set)
     * @param recordId  ID of the record to edit, or {@code null} to create a new record
     * @param context   the active {@link VortexCrudContext}
     * @param onSaved   optional callback invoked with the saved entity
     */
    public static <ModelClass, FieldType, RepositoryType> Component form(
            FormRoute<ModelClass, FieldType, RepositoryType> formRoute,
            Object recordId,
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            Consumer<ModelClass> onSaved) {
        DataStoreConfig<ModelClass, FieldType, RepositoryType> config = formRoute.dataStoreConfig();
        VortexCrudDataStore<FieldType, ModelClass> dataStore = config.dataStoreInstance();
        boolean creationMode = recordId == null;
        ModelClass entity = creationMode ? dataStore.newInstance() : dataStore.getRecordById(recordId);
        if (entity == null) {
            throw new IllegalArgumentException("Record not found: " + recordId);
        }

        FormRoute<ModelClass, FieldType, RepositoryType> recordForm = creationMode ? formRoute : formRoute.forRecord(entity);
        boolean canWrite = context.canWrite(recordForm, entity);
        Runnable saveUpdate = creationMode || !canWrite ? null
                : dataStore.guardFormUpdate(entity, context.transactions(), () -> dataStore.updateRecord(entity));

        VerticalLayout container = new VerticalLayout();
        container.setPadding(false);
        container.setWidthFull();

        if (recordForm.helpText() != null && !recordForm.helpText().isBlank()) {
            Div help = new Div(container.getTranslation(recordForm.helpText()));
            help.getStyle()
                    .set("padding", "var(--vaadin-padding-s, 10px) var(--vaadin-padding-m, 14px)")
                    .set("border-inline-start", "3px solid var(--aura-accent-text-color, var(--lumo-primary-color))")
                    .set("background", "var(--vaadin-background-container, var(--lumo-contrast-5pct))")
                    .set("border-radius", "var(--vaadin-radius-m, 8px)")
                    .set("font-size", "var(--aura-font-size-s, 0.875rem)")
                    .set("width", "100%");
            container.add(help);
        }

        FormLayout form = new FormLayout();
        form.setMaxWidth("1000px");
        Binder<Object> binder = new Binder<>();
        FormCreator<ModelClass, FieldType, RepositoryType> formCreator = context.formCreator();
        Map<FieldType, Component> components = new java.util.HashMap<>(formCreator.bindAndAddToLayout(
                config.factory(), recordForm, recordForm.fields(), entity, context, config, binder, form));
        List<InternalFormElement<FieldType>> contextElements = recordForm.contextFields();
        boolean hasContextColumn = contextElements != null && !contextElements.isEmpty();
        FormLayout contextForm = null;
        if (hasContextColumn) {
            contextForm = new FormLayout();
            contextForm.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1, FormLayout.ResponsiveStep.LabelsPosition.TOP));
            components.putAll(formCreator.bindAndAddToLayout(
                    config.factory(), recordForm, contextElements, entity, context, config, binder, contextForm));
        }
        binder.setBean(entity);

        if (recordForm.dynamicFields() != null) {
            new DynamicFieldsRenderer<ModelClass, FieldType, RepositoryType>(!canWrite)
                    .bindAndAddToLayout(recordForm.dynamicFields(), config.factory(), entity, context, binder, form);
        }
        if (recordForm.formLogic() != null) {
            recordForm.formLogic().init(binder, components, entity, context);
        }

        if (hasContextColumn) {
            Div mainCol = new Div(form);
            mainCol.addClassName("vortex-form-main-column");
            Aside contextCol = new Aside(contextForm);
            contextCol.addClassName("vortex-form-context-column");
            Div twoColumn = new Div(mainCol, contextCol);
            twoColumn.addClassName("vortex-form-two-column");
            container.add(twoColumn);
        } else {
            container.add(form);
        }

        if (canWrite) {
            Button save = new Button(container.getTranslation("button.save.title"), e -> {
                try {
                    HookValidationException.clearComponentErrors(components);
                    binder.writeBean(entity);
                    if (recordForm.formValidators() != null) {
                        for (FormValidator<ModelClass, FieldType> v : recordForm.formValidators()) {
                            v.validate(entity, context.reflectionService());
                        }
                    }
                    ModelClass saved;
                    if (!creationMode) {
                        saveUpdate.run();
                        saved = entity;
                    } else {
                        Object newId = dataStore.insertRecord(entity);
                        saved = dataStore.getRecordById(newId);
                    }
                    binder.setBean(saved);
                    Notification n = Notification.show(container.getTranslation("form.notification.successfully-saved"));
                    n.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
                    if (onSaved != null) {
                        onSaved.accept(saved);
                    }
                } catch (ValidationException ex) {
                    Notification n = Notification.show(container.getTranslation("form.notification.failed-to-save", ex.getMessage()));
                    n.addThemeVariants(NotificationVariant.LUMO_ERROR);
                } catch (HookValidationException ex) {
                    ex.applyToComponents(components);
                    ex.show(container);
                }
            });
            save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            container.add(new HorizontalLayout(save));
        }

        return container;
    }

    /**
     * Renders a configured {@link ListRoute} as a standalone lazy-loading {@link Grid}.
     */
    @SuppressWarnings("unchecked")
    public static <ModelClass, FieldType, RepositoryType> Grid<Object> grid(
            ListRoute<ModelClass, FieldType, RepositoryType> listRoute,
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            Consumer<ModelClass> onRowClick) {
        DataStoreConfig<ModelClass, FieldType, RepositoryType> config = listRoute.dataStoreConfig();
        VortexCrudDataStore<FieldType, ?> dataStore = config.dataStoreInstance();
        List<RouteFilter<FieldType>> filters = listRoute.filters() != null ? new ArrayList<>(listRoute.filters()) : List.of();

        Grid<Object> grid = new Grid<>();
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER);
        grid.setWidthFull();
        grid.setMaxHeight("600px");

        for (InternalFormElement<FieldType> col : listRoute.columns()) {
            Field<ModelClass, FieldType, RepositoryType> fieldDef = config.fields().get(col.field());
            context.columnCallbackRegistry().getCallback(listRoute)
                    .addColumn(grid, col, config.factory(), fieldDef);
        }

        var provider = new GenericFilterableDataProvider<>(dataStore, listRoute.searchField(), filters);
        grid.setDataProvider(provider);
        grid.setEmptyStateText(grid.getTranslation("empty.no-items"));
        if (onRowClick != null) {
            grid.addItemClickListener(e -> onRowClick.accept((ModelClass) e.getItem()));
        }
        return grid;
    }
}
