package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

import com.github.appreciated.vortex_crud.core.config.model.CollectionConfiguration;
import com.github.appreciated.vortex_crud.core.config.model.FormRouteProvider;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.dialog.Dialog;
import jakarta.annotation.Nullable;

public interface VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> {

    /**
     * Creates a dialog initialized with an extensible {@link DialogPayload}.
     * Callers may pass built-in payloads ({@link FormDialogPayload}, {@link ConnectDialogPayload})
     * or their own custom {@link DialogPayload} / {@link EntityDialogPayload} implementations.
     */
    Dialog create(@Nullable DialogPayload payload,
                  FormRouteProvider<ModelClass, FieldType, RepositoryType> formRouteRenderer,
                  CollectionConfiguration<ModelClass, FieldType, RepositoryType> config,
                  VortexCrudDataStore<FieldType, ModelClass> dataStore,
                  VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                  OnStoreListener storeListener,
                  OnCancelListener cancelListener);

    /**
     * Convenience overload preserving compatibility with single-foreign-key callers.
     */
    default Dialog create(@Nullable Object entityId,
                          @Nullable Object foreignKeyValue,
                          @Nullable FieldType foreignKeyField,
                          FormRouteProvider<ModelClass, FieldType, RepositoryType> formRouteRenderer,
                          CollectionConfiguration<ModelClass, FieldType, RepositoryType> config,
                          VortexCrudDataStore<FieldType, ModelClass> dataStore,
                          VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                          OnStoreListener storeListener,
                          OnCancelListener cancelListener) {
        FormDialogPayload.Builder<FieldType> builder = FormDialogPayload.<FieldType>builder()
                .entityId(entityId);
        if (foreignKeyField != null && foreignKeyValue != null) {
            builder.field(foreignKeyField, foreignKeyValue);
        }
        return create(builder.build(), formRouteRenderer, config, dataStore, context, storeListener, cancelListener);
    }
}
