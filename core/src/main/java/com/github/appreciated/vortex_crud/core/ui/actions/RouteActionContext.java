package com.github.appreciated.vortex_crud.core.ui.actions;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Context object provided to route actions when they are executed.
 * Contains access to the data store, selected entities, and utility methods.
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * SingleEntityRouteAction.<Task>builder()
 *     .componentFactory(() -> new Button("Approve"))
 *     .handler(context -> {
 *         Task task = context.getFirstSelectedEntity();
 *         task.setStatus("APPROVED");
 *         context.getDataStore().updateRecord(task);
 *         context.getRefreshCallback().run();
 *     })
 *     .build()
 * }</pre>
 *
 * @param <FieldType> The type used to identify fields in the data store
 * @param <ModelClass> The type of entity
 */
@Accessors(fluent = true)
@Builder
@Getter
public class RouteActionContext<FieldType, ModelClass> implements Serializable {

    /**
     * The data store for performing CRUD operations
     */
    private final VortexCrudDataStore<FieldType, ModelClass> dataStore;

    /**
     * The currently selected entities (maybe empty)
     */
    private final List<ModelClass> selectedEntities;

    /**
     * Callback to refresh the view after actions are performed
     */
    private final Runnable refreshCallback;

    /**
     * Reference to the view component (for advanced use cases)
     */
    private final Component viewComponent;

    /**
     * Custom attributes map to pass arbitrary data to the action context.
     */
    @Builder.Default
    private final Map<String, Object> attributes = new HashMap<>();

    /**
     * Gets the first selected entity.
     * Useful for single-entity actions.
     *
     * @return The first selected entity, or null if no entities are selected
     */
    public ModelClass getFirstSelectedEntity() {
        return selectedEntities != null && !selectedEntities.isEmpty()
            ? selectedEntities.get(0)
            : null;
    }

    /**
     * The first selected entity as its actual type. With JPA this is the only way to read it, because the configuration
     * describes entities by their repository.
     */
    public <T> T selected(Class<T> type) {
        return type.cast(getFirstSelectedEntity());
    }

    /**
     * Changes the selected entity, saves it and refreshes the view.
     */
    public <T> void updateSelected(Class<T> type, Consumer<T> change) {
        change.accept(selected(type));
        dataStore.updateRecord(getFirstSelectedEntity());
        refreshCallback.run();
    }

    public record BatchResult(int succeeded, int failed, List<String> errors) {
    }

    /**
     * Runs {@code operation} for every selected entity, capturing per-item validation/runtime errors
     * so remaining records still process, showing a summary notification, and refreshing the view.
     */
    public BatchResult executeBatch(Consumer<ModelClass> operation) {
        List<ModelClass> items = selectedEntities != null ? selectedEntities : List.of();
        int succeeded = 0;
        List<String> errors = new ArrayList<>();
        for (ModelClass item : items) {
            try {
                operation.accept(item);
                succeeded++;
            } catch (HookValidationException e) {
                errors.add(translateError(e));
            } catch (RuntimeException e) {
                errors.add(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
            }
        }
        if (refreshCallback != null) {
            refreshCallback.run();
        }
        if (com.vaadin.flow.component.UI.getCurrent() != null) {
            if (errors.isEmpty()) {
                String msg = viewComponent != null
                        ? viewComponent.getTranslation("bulk.completed", succeeded)
                        : succeeded + " updated";
                showSuccessNotification(msg);
            } else {
                String msg = viewComponent != null
                        ? viewComponent.getTranslation("bulk.completed-with-errors", succeeded, errors.size(), errors.getFirst())
                        : succeeded + " updated, " + errors.size() + " failed: " + errors.getFirst();
                showErrorNotification(msg);
            }
        }
        return new BatchResult(succeeded, errors.size(), List.copyOf(errors));
    }

    private String translateError(HookValidationException e) {
        return viewComponent != null ? e.getMessage(viewComponent) : e.getMessage();
    }

    /**
     * Gets the number of selected entities.
     *
     * @return The count of selected entities
     */
    public int getSelectionCount() {
        return selectedEntities != null ? selectedEntities.size() : 0;
    }

    /**
     * Retrieves a custom attribute by key.
     *
     * @param key The key of the attribute
     * @return The value of the attribute, or null if not found
     */
    public Object getAttribute(String key) {
        return attributes.get(key);
    }

    /**
     * Shows a success notification with the given message.
     *
     * @param message The message to display
     */
    public void showSuccessNotification(String message) {
        Notification notification = Notification.show(message);
        notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
        notification.setPosition(Notification.Position.TOP_CENTER);
    }

    /**
     * Shows an error notification with the given message.
     *
     * @param message The message to display
     */
    public void showErrorNotification(String message) {
        Notification notification = Notification.show(message);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
        notification.setPosition(Notification.Position.TOP_CENTER);
    }

    /**
     * Shows an info notification with the given message.
     *
     * @param message The message to display
     */
    public void showInfoNotification(String message) {
        Notification notification = Notification.show(message);
        notification.setPosition(Notification.Position.TOP_CENTER);
    }

    /**
     * Shows a warning notification with the given message.
     *
     * @param message The message to display
     */
    public void showWarningNotification(String message) {
        Notification notification = Notification.show(message);
        notification.addThemeVariants(NotificationVariant.LUMO_CONTRAST);
        notification.setPosition(Notification.Position.TOP_CENTER);
    }
}
