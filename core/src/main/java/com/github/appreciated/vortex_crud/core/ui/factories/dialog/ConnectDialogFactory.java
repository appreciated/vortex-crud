package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

import com.github.appreciated.vortex_crud.core.data_provider.GenericFilterableDataProvider;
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
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import jakarta.annotation.Nullable;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

        Map<String, Object> connected = byId(manyToManyPersistenceStrategy.resolveManyToMany(dataStore, manyToMany, entityId), dataStoreUtilStrategy);

        List<FieldType> children = collectionConfiguration.children();
        MultiSelectComboBox<Object> connections = new MultiSelectComboBox<>();
        connections.setAriaLabel(dialog.getTranslation("button.link.title"));
        connections.setWidthFull();
        connections.setItems(new GenericFilterableDataProvider<>(dataStore, children.getFirst(), List.of()) {
            @Override
            public Object getId(Object item) {
                return dataStoreUtilStrategy.getId(item);
            }
        });
        connections.setItemLabelGenerator(obj -> children.stream()
                .map(field -> Objects.toString(reflectionService.getValue(obj, field), ""))
                .collect(Collectors.joining(",")));
        connections.setValue(new LinkedHashSet<>(connected.values()));

        layout.add(connections);

        // Footer buttons
        Button cancelButton = new Button(dialog.getTranslation("button.cancel.title"), event -> {
            cancelListener.onCancel();
            dialog.close();
        });
        Button connectButton = new Button(dialog.getTranslation("button.link.title"), event -> {
            Map<String, Object> selected = byId(connections.getValue(), dataStoreUtilStrategy);
            List<Object> toBeInserted = missingIn(connected, selected);

            // Insert new connections
            if (!toBeInserted.isEmpty()) {
                manyToManyPersistenceStrategy.insert(foreignKeyValue, toBeInserted, manyToMany);
            }

            List<Object> toBeDeleted = missingIn(selected, connected);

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

    private static Map<String, Object> byId(Collection<?> records, VortexCrudDataStoreUtilStrategy dataStoreUtil) {
        Map<String, Object> byId = new LinkedHashMap<>();
        records.forEach(record -> byId.put(dataStoreUtil.getId(record), record));
        return byId;
    }

    private static List<Object> missingIn(Map<String, Object> existing, Map<String, Object> records) {
        return records.entrySet().stream().filter(entry -> !existing.containsKey(entry.getKey())).map(Map.Entry::getValue).toList();
    }
}
