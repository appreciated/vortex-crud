package com.github.appreciated.vortex_forge.core.ui.actions;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableBiConsumer;
import com.vaadin.flow.function.SerializableConsumer;
import com.vaadin.flow.function.SerializableSupplier;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.Accessors;

/**
 * A route action that operates on one or more selected entities in a list/grid view.
 * <p>
 * When configured on a {@link com.github.appreciated.vortex_forge.core.config.model.ListRoute},
 * the grid automatically enables multi-select checkboxes and updates this action's enabled state
 * whenever the selection changes.
 * <p>
 * Supply either {@link #handler} for full control over the batch, or {@link #eachEntity} to run
 * an operation on every selected record with automatic per-item error capture, summary feedback,
 * and grid refresh. Set {@link #confirmTitleKey} (and optionally {@link #confirmMessageKey}) to
 * prompt the user with a confirmation dialog before executing.
 */
@Accessors(fluent = true)
@Builder
@Getter
@UsesI18nKeys({"bulk.selected", "bulk.confirm", "bulk.completed", "bulk.completed-with-errors", "button.cancel.title"})
public class MultiEntityRouteAction<FieldType, ModelClass> implements RouteAction<FieldType, ModelClass> {

    /**
     * Factory for creating the component (button, menu item, etc.)
     */
    private final SerializableSupplier<Component> componentFactory;

    /**
     * Handler that executes when the component is clicked.
     */
    private final SerializableConsumer<RouteActionContext<FieldType, ModelClass>> handler;

    /**
     * Optional per-entity operation executed via {@link RouteActionContext#executeBatch} when {@link #handler} is null.
     */
    private final SerializableBiConsumer<ModelClass, RouteActionContext<FieldType, ModelClass>> eachEntity;

    /**
     * Optional i18n key for a confirmation dialog title. When set, a confirmation dialog is shown before executing.
     */
    @I18nKey
    private final String confirmTitleKey;

    /**
     * Optional i18n key for the confirmation dialog message; receives the selection count as {@code {0}}.
     */
    @I18nKey
    private final String confirmMessageKey;

    /**
     * Whether the confirmation button should be styled as destructive (error primary).
     */
    @Builder.Default
    private final boolean confirmDestructive = false;

    /**
     * Determines if this action should be visible (defaults to true)
     */
    @Builder.Default
    private final boolean visible = true;

    /**
     * Minimum number of entities required for this action (defaults to 1)
     */
    @Builder.Default
    private final int minSelectionCount = 1;

    /**
     * Maximum number of entities allowed for this action (defaults to unlimited)
     */
    @Builder.Default
    private final int maxSelectionCount = Integer.MAX_VALUE;

    @Override
    public void handle(RouteActionContext<FieldType, ModelClass> context) {
        if (handler != null) {
            handler.accept(context);
        } else if (eachEntity != null) {
            context.executeBatch(entity -> eachEntity.accept(entity, context));
        }
    }

    /**
     * Multi entity actions are enabled when the selection count is within the specified range.
     *
     * @param context The current action context
     * @return true if the selection count is within the valid range, false otherwise
     */
    @Override
    public boolean isEnabled(RouteActionContext<FieldType, ModelClass> context) {
        int count = context.getSelectionCount();
        return count >= minSelectionCount && count <= maxSelectionCount;
    }
}
