package com.github.appreciated.vortex_forge.core.ui.factories.dialog;

import com.github.appreciated.vortex_forge.core.config.model.CollectionConfiguration;
import com.github.appreciated.vortex_forge.core.config.model.FormRouteProvider;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.dialog.Dialog;
import jakarta.annotation.Nullable;

public interface VortexDialogFactory<ModelClass, FieldType, RepositoryType> {

    /**
     * Creates a dialog initialized with an extensible {@link DialogPayload}.
     * Callers may pass built-in payloads ({@link FormDialogPayload}, {@link ConnectDialogPayload})
     * or their own custom {@link DialogPayload} / {@link EntityDialogPayload} implementations.
     */
    Dialog create(@Nullable DialogPayload payload,
                  FormRouteProvider<ModelClass, FieldType, RepositoryType> formRouteRenderer,
                  CollectionConfiguration<ModelClass, FieldType, RepositoryType> config,
                  VortexDataStore<FieldType, ModelClass> dataStore,
                  VortexContext<ModelClass, FieldType, RepositoryType> context,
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
                          VortexDataStore<FieldType, ModelClass> dataStore,
                          VortexContext<ModelClass, FieldType, RepositoryType> context,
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
