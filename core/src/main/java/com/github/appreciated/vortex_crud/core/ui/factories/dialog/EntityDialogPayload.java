package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import jakarta.annotation.Nullable;

/**
 * Extension of {@link DialogPayload} for user-defined payloads that know how to initialize
 * or mutate an entity inside {@link AbstractFormDialogFactory}.
 * <p>
 * By implementing this interface, custom application payloads work seamlessly with the built-in
 * {@link FormDialogFactory} and {@link FormSlideFactory} without needing to subclass them.
 *
 * @param <ModelClass> the entity/record type
 * @param <FieldType>  the field identifier type (e.g. {@code Field} for JPA or {@code TableField} for jOOQ)
 */
public interface EntityDialogPayload<ModelClass, FieldType> extends DialogPayload {

    /**
     * Optional ID of an existing entity to edit. Returning {@code null} signals creation of a new entity.
     */
    @Nullable
    default Object entityId() {
        return null;
    }

    /**
     * Invoked before the form binder populates UI fields, allowing the payload to pre-fill
     * fields on the entity so they are immediately visible in the dialog.
     */
    void applyBeforeBind(ModelClass entity,
                         VortexCrudDataStore<FieldType, ModelClass> dataStore,
                         VortexCrudContext<ModelClass, FieldType, ?> context);

    /**
     * Invoked after {@code binder.writeBean(entity)} and before persisting the entity.
     * Useful for enforcing hidden foreign keys or derived values that are not bound to visible form fields.
     */
    default void applyBeforeSave(ModelClass entity,
                                 VortexCrudDataStore<FieldType, ModelClass> dataStore,
                                 VortexCrudContext<ModelClass, FieldType, ?> context) {
        // No-op by default
    }
}
