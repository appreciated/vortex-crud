package com.github.appreciated.vortex_crud.core.ui.components;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.ui.actions.MultiEntityRouteAction;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteActionContext;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIconSet;
import com.vaadin.flow.component.*;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dependency.CssImport;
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
@CssImport("./vortex-route-header.css")
public class RouteHeaderBarWithSaveDeleteBack extends HorizontalLayout {

    private Button deleteButton;
    private final List<Runnable> actionStateRefreshers = new ArrayList<>();


    public RouteHeaderBarWithSaveDeleteBack(boolean isWrapped,
                                            boolean creationMode,
                                            ComponentEventListener<ClickEvent<Button>> onSave,
                                            ComponentEventListener<ClickEvent<Button>> onAdd,
                                            ComponentEventListener<ClickEvent<Button>> onDelete,
                                            ComponentEventListener<ClickEvent<Button>> onBack,
                                            Component titleComponent) {
        this(isWrapped, creationMode, onSave, onAdd, onDelete, onBack, titleComponent, VortexCrudIconSet.vaadinDefaults());
    }

    public RouteHeaderBarWithSaveDeleteBack(boolean isWrapped,
                                            boolean creationMode,
                                            ComponentEventListener<ClickEvent<Button>> onSave,
                                            ComponentEventListener<ClickEvent<Button>> onAdd,
                                            ComponentEventListener<ClickEvent<Button>> onDelete,
                                            ComponentEventListener<ClickEvent<Button>> onBack,
                                            Component titleComponent,
                                            VortexCrudIconSet iconSet) {
        addClassName("vortex-route-header-bar");
        VortexCrudIconSet icons = iconSet != null ? iconSet : VortexCrudIconSet.vaadinDefaults();
        if (onBack != null) {
            Button back = new Button(icons.create(VortexCrudIcon.PREVIOUS), onBack);
            back.addClassName("route-back-button");
            back.addThemeVariants(ButtonVariant.LUMO_ICON);
            back.setAriaLabel("Back");

            if (isWrapped) {
                back.getStyle().set("display", "none");
                back.addClassName("mobile-back-button");
            }

            add(back);
        }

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
            deleteButton = new Button(getTranslation("button.delete.title"), onDelete);
            deleteButton.addThemeVariants(LUMO_ERROR);
            deleteButton.addClassName("vortex-delete-button");
            add(deleteButton);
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

            Component component = action.componentFactory().get();

            if (component instanceof ClickNotifier) {
                ((ClickNotifier<?>) component).addClickListener(event -> {
                    contextProvider.accept(context -> executeWithOptionalConfirm(action, context));
                });
            }

            Runnable refreshState = () -> contextProvider.accept(context -> {
                component.setVisible(action.isVisible(context));
                if (component instanceof HasEnabled hasEnabled) {
                    hasEnabled.setEnabled(action.isEnabled(context));
                }
            });
            actionStateRefreshers.add(refreshState);
            refreshState.run();

            if (deleteButton != null) {
                addComponentAtIndex(indexOf(deleteButton), component);
            } else {
                add(component);
            }
        }
    }

    public void updateActionStates() {
        actionStateRefreshers.forEach(Runnable::run);
    }

    private <FieldType, ModelClass> void executeWithOptionalConfirm(RouteAction<FieldType, ModelClass> action,
                                                                    RouteActionContext<FieldType, ModelClass> context) {
        if (action instanceof MultiEntityRouteAction<?, ?> multi && multi.confirmTitleKey() != null) {
            ConfirmDialog dialog = new ConfirmDialog();
            dialog.setHeader(getTranslation(multi.confirmTitleKey()));
            if (multi.confirmMessageKey() != null) {
                dialog.setText(getTranslation(multi.confirmMessageKey(), context.getSelectionCount()));
            }
            dialog.setCancelable(true);
            dialog.setCancelText(getTranslation("button.cancel.title"));
            dialog.setConfirmText(getTranslation("bulk.confirm"));
            if (multi.confirmDestructive()) {
                dialog.setConfirmButtonTheme("error primary");
            }
            dialog.addConfirmListener(e -> run(action, context));
            dialog.open();
            return;
        }
        run(action, context);
    }

    private <FieldType, ModelClass> void run(RouteAction<FieldType, ModelClass> action,
                                                 RouteActionContext<FieldType, ModelClass> context) {
        try {
            action.handle(context);
        } catch (HookValidationException rejected) {
            context.showErrorNotification(rejected.getMessage(this));
        }
    }

}
