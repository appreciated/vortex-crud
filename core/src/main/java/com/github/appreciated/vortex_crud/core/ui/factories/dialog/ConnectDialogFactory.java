package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.ManyToManyPersistenceStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.ModalityMode;
import com.vaadin.flow.component.Unit;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.listbox.MultiSelectListBox;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import jakarta.annotation.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@UsesI18nKeys({"button.link.title", "button.cancel.title"})
public class ConnectDialogFactory<ModelClass, FieldType, RepositoryType> implements VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Dialog create(@Nullable DialogPayload payload,
                         FormRouteProvider<ModelClass, FieldType, RepositoryType> formRouteRenderer,
                         CollectionConfiguration<ModelClass, FieldType, RepositoryType> collectionConfiguration,
                         VortexCrudDataStore<FieldType, ModelClass> dataStore,
                         VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                         OnStoreListener storeListener,
                         OnCancelListener cancelListener) {
        Object entityId = null;
        Object foreignKeyValue = null;
        if (payload instanceof ConnectDialogPayload<?> connectPayload) {
            entityId = connectPayload.entityId();
            foreignKeyValue = connectPayload.foreignKeyValue();
        } else if (payload instanceof FormDialogPayload<?> formPayload) {
            entityId = formPayload.entityId();
            foreignKeyValue = formPayload.initialFieldValues().values().stream().findFirst().orElse(entityId);
        } else if (payload instanceof EntityDialogPayload<?, ?> entityPayload) {
            entityId = entityPayload.entityId();
            foreignKeyValue = entityId;
        }
        return createConnectDialog(entityId, foreignKeyValue, collectionConfiguration, dataStore, context, storeListener, cancelListener);
    }

    @Override
    public Dialog create(@Nullable Object entityId,
                         @Nullable Object foreignKeyValue,
                         @Nullable FieldType foreignKeyField,
                         FormRouteProvider<ModelClass, FieldType, RepositoryType> formRouteRenderer,
                         CollectionConfiguration<ModelClass, FieldType, RepositoryType> collectionConfiguration,
                         VortexCrudDataStore<FieldType, ModelClass> dataStore,
                         VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                         OnStoreListener storeListener,
                         OnCancelListener cancelListener) {
        return create(
                new ConnectDialogPayload<>(entityId, foreignKeyValue, foreignKeyField),
                formRouteRenderer,
                collectionConfiguration,
                dataStore,
                context,
                storeListener,
                cancelListener
        );
    }

    private Dialog createConnectDialog(@Nullable Object entityId,
                                       @Nullable Object foreignKeyValue,
                                       CollectionConfiguration<ModelClass, FieldType, RepositoryType> collectionConfiguration,
                                       VortexCrudDataStore<FieldType, ModelClass> dataStore,
                                       VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                       OnStoreListener storeListener,
                                       OnCancelListener cancelListener) {

        ManyToManyPersistenceStrategy<ModelClass, FieldType, RepositoryType> manyToManyPersistenceStrategy = context.manyToManyPersistenceStrategy();
        ReflectionService<FieldType> reflectionService = context.reflectionService();
        VortexCrudDataStoreUtilStrategy dataStoreUtilStrategy = context.dataStoreUtil();

        ManyToMany<ModelClass, FieldType, RepositoryType> manyToMany = collectionConfiguration.manyToMany();
        Dialog dialog = new Dialog();
        dialog.setMaxWidth("1200px");
        dialog.setHeaderTitle(dialog.getTranslation("button.link.title"));

        VerticalLayout layout = new VerticalLayout();
        layout.setPadding(false);
        layout.setSpacing(false);

        // Fetch available connections
        HashMap<String, Object> availableConnections = new HashMap<>(dataStore.getRecordsFromTable(0, Integer.MAX_VALUE)
                .stream()
                .map(o -> (Object) o)
                .collect(Collectors.toMap(dataStoreUtilStrategy::getId, o -> o)));

        List<ModelClass> list = manyToManyPersistenceStrategy.resolveManyToMany(
                dataStore,
                manyToMany,
                entityId
        ).stream().toList();
        Set<Object> previousAssociativeEntries = list.stream()
                .map(dataStoreId -> availableConnections.get(dataStoreUtilStrategy.getId(dataStoreId)))
                .collect(Collectors.toSet());

        // Create a list of selectable items
        MultiSelectListBox<Object> connectionList = new MultiSelectListBox<>();
        connectionList.setItems(availableConnections.values());
        List<FieldType> children = collectionConfiguration.children();
        connectionList.setItemLabelGenerator(obj -> children.stream()
                .map(fieldId -> {
                    try {
                        Object value = reflectionService.getValue(obj, fieldId);
                        return value != null ? value.toString() : "";
                    } catch (Exception e) {
                        return "";
                    }
                })
                .collect(Collectors.joining(","))
        );
        connectionList.setValue(previousAssociativeEntries);

        layout.add(connectionList);

        // Footer buttons
        Button cancelButton = new Button(dialog.getTranslation("button.cancel.title"), event -> {
            cancelListener.onCancel();
            dialog.close();
        });
        Button connectButton = new Button(dialog.getTranslation("button.link.title"), event -> {
            Set<Object> newSelectedConnections = connectionList.getSelectedItems();

            // Find objects to insert (new connections)
            List<Object> toBeInserted = newSelectedConnections.stream()
                    .filter(selection -> !previousAssociativeEntries.contains(selection))
                    .toList();

            // Insert new connections
            if (!toBeInserted.isEmpty()) {
                manyToManyPersistenceStrategy.insert(foreignKeyValue, toBeInserted, manyToMany);
            }

            // Find objects to delete (removed connections)
            List<Object> toBeDeleted = previousAssociativeEntries.stream()
                    .filter(connection -> !newSelectedConnections.contains(connection))
                    .toList();

            // Delete removed connections
            if (!toBeDeleted.isEmpty()) {
                manyToManyPersistenceStrategy.deleteAll(foreignKeyValue, toBeDeleted, manyToMany);
            }

            storeListener.onStore();
            dialog.close();
        });
        connectButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        dialog.add(layout);
        dialog.getFooter().add(cancelButton, connectButton);

        dialog.setModality(ModalityMode.VISUAL);
        dialog.setDraggable(false);
        dialog.setMinWidth(500, Unit.PIXELS);
        return dialog;
    }
}
