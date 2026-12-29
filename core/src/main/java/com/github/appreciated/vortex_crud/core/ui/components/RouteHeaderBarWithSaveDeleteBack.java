package com.github.appreciated.vortex_crud.core.ui.components;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteActionContext;
import com.vaadin.flow.component.*;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.vaadin.flow.component.button.ButtonVariant.LUMO_ERROR;
import static com.vaadin.flow.component.button.ButtonVariant.LUMO_PRIMARY;
import static com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER;

/**
 * Header bar component for routes with standard buttons (save, delete, back)
 * and support for custom route actions.
 */
public class RouteHeaderBarWithSaveDeleteBack extends HorizontalLayout {

    private final List<ActionComponentBinding<?, ?>> actionBindings = new ArrayList<>();

    public RouteHeaderBarWithSaveDeleteBack(boolean isWrapped,
                                            boolean creationMode,
                                            ComponentEventListener<ClickEvent<Button>> onSave,
                                            ComponentEventListener<ClickEvent<Button>> onAdd,
                                            ComponentEventListener<ClickEvent<Button>> onDelete,
                                            ComponentEventListener<ClickEvent<Button>> onBack,
                                            Component titleComponent) {

        if (onBack != null) {
            Button back = new Button(VaadinIcon.ANGLE_LEFT.create(), onBack);
            back.addClassName("route-back-button");
            back.getStyle().set("font-size", "1.6em")
                    .set("border-radius", "100%")
                    .set("box-sizing", "content-box");

            if (isWrapped) {
                back.getStyle().set("display", "none");
                back.addClassName("mobile-back-button");
            }

            add(back);
        }

        // Add the form and buttons to the layout
        add(titleComponent);
        if (onAdd != null) {
            Button add = new Button(getTranslation("button.create.title"), onAdd);
            add.addThemeVariants(LUMO_PRIMARY);
            add(add);
        }

        if (onSave != null) {
            Button save = new Button(getTranslation("button.save.title"), onSave);
            save.addThemeVariants(LUMO_PRIMARY);
            add(save);
        }

        if (!creationMode && onDelete != null) {
            // Generic Delete button
            Button delete = new Button(getTranslation("button.delete.title"), onDelete);
            delete.addThemeVariants(LUMO_ERROR);
            add(delete);
        }
        setAlignItems(CENTER);
        setMinHeight("53px");
        getStyle().set("box-sizing", "content-box");
    }

    /**
     * Shows the actions of a form for the record that is open in it. They change data, so users without write access
     * don't get them. Changes that aren't saved yet are not part of the record an action receives.
     *
     * @param refresh called by an action after it changed the record
     */
    public <FieldType, ModelClass, RepositoryType> void renderRecordActions(
            RouteRenderer<ModelClass, FieldType, RepositoryType> form,
            ModelClass entity,
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            Runnable refresh) {
        if (!context.canWrite(form, entity)) {
            return;
        }
        VortexCrudDataStore<FieldType, ModelClass> dataStore = form.dataStoreInstance();
        renderActions(form.actions(), consumer -> consumer.accept(RouteActionContext.<FieldType, ModelClass>builder()
                .dataStore(dataStore)
                // The form writes its input into the entity right away, so an action has to load the stored record
                .selectedEntities(List.of(isAttached() ? dataStore.getRecordById(context.reflectionService().getId(entity)) : entity))
                .refreshCallback(refresh)
                .viewComponent(this)
                .build()));
    }

    /**
     * Renders custom route actions and registers their handlers.
     * This method should be called after the standard buttons are added.
     *
     * @param actions The list of route actions to render
     * @param contextProvider Provider for the current action context (allows dynamic updates)
     * @param <FieldType> The type used to identify fields
     * @param <ModelClass> The type of entity
     */
    public <FieldType, ModelClass> void renderActions(
            List<RouteAction<FieldType, ModelClass>> actions,
            Consumer<Consumer<RouteActionContext<FieldType, ModelClass>>> contextProvider) {

        if (actions == null || actions.isEmpty()) {
            return;
        }

        for (RouteAction<FieldType, ModelClass> action : actions) {
            if (!action.visible()) {
                continue;
            }

            // Create the component using the factory
            Component component = action.componentFactory().get();

            // Register click listener if component supports clicking
            if (component instanceof ClickNotifier) {
                ((ClickNotifier<?>) component).addClickListener(event -> {
                    contextProvider.accept(context -> run(action, context));
                });
            }

            // Store binding for enablement updates
            ActionComponentBinding<FieldType, ModelClass> binding =
                    new ActionComponentBinding<>(action, component);
            actionBindings.add(binding);

            // Set initial enabled state
            contextProvider.accept(context -> updateComponentEnabledState(binding, context));

            // Add to layout
            add(component);
        }
    }

    private <FieldType, ModelClass> void run(RouteAction<FieldType, ModelClass> action,
                                                 RouteActionContext<FieldType, ModelClass> context) {
        try {
            action.handle(context);
        } catch (HookValidationException rejected) {
            context.showErrorNotification(rejected.getMessage(this));
        }
    }

    /**
     * Updates the enabled state of all action components based on current context.
     * Call this method when the selection state changes.
     *
     * @param context The current action context
     * @param <FieldType> The type used to identify fields
     * @param <ModelClass> The type of entity
     */
    public <FieldType, ModelClass> void updateActionStates(RouteActionContext<FieldType, ModelClass> context) {
        for (ActionComponentBinding<?, ?> binding : actionBindings) {
            @SuppressWarnings("unchecked")
            ActionComponentBinding<FieldType, ModelClass> typedBinding =
                    (ActionComponentBinding<FieldType, ModelClass>) binding;
            updateComponentEnabledState(typedBinding, context);
        }
    }

    private <FieldType, ModelClass> void updateComponentEnabledState(
            ActionComponentBinding<FieldType, ModelClass> binding,
            RouteActionContext<FieldType, ModelClass> context) {

        if (binding.component instanceof HasEnabled) {
            boolean enabled = binding.action.isEnabled(context);
            ((HasEnabled) binding.component).setEnabled(enabled);
        }
    }

    /**
     * Internal class to bind actions to their components for state management
     */
    private static class ActionComponentBinding<FieldType, ModelClass> {
        final RouteAction<FieldType, ModelClass> action;
        final Component component;

        ActionComponentBinding(RouteAction<FieldType, ModelClass> action, Component component) {
            this.action = action;
            this.component = component;
        }
    }
}
