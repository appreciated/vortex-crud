package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Other records that a user connects with a record before it exists. They are connected when the form is saved, in the
 * transaction that creates the record.
 */
public final class ConnectionsOfNewRecord {

    private final Consumer<Object> connect;

    private ConnectionsOfNewRecord(Consumer<Object> connect) {
        this.connect = connect;
    }

    /** @param connect gets the ID of the new record */
    public static void connectOnSave(Component input, Consumer<Object> connect) {
        ComponentUtil.setData(input, ConnectionsOfNewRecord.class, new ConnectionsOfNewRecord(connect));
    }

    /** Creates the record and connects what the user has chosen in the form, or does nothing if one of it fails. */
    public static <ModelClass, FieldType> Object insert(VortexDataStore<FieldType, ModelClass> dataStore, ModelClass entity,
                                                        Component form, VortexContext<ModelClass, FieldType, ?> context) {
        List<ConnectionsOfNewRecord> connections = new ArrayList<>();
        collect(form, connections);
        if (connections.isEmpty()) {
            return dataStore.insertRecord(entity);
        }
        Object givenId = context.reflectionService().getId(entity);
        try {
            return context.transactions().execute(() -> {
                Object id = dataStore.insertRecord(entity);
                connections.forEach(connection -> connection.connect.accept(id));
                return id;
            });
        } catch (RuntimeException failure) {
            // The record doesn't exist, so the form has to create it again
            context.reflectionService().setId(entity, givenId);
            throw failure;
        }
    }

    private static void collect(Component component, List<ConnectionsOfNewRecord> connections) {
        ConnectionsOfNewRecord own = ComponentUtil.getData(component, ConnectionsOfNewRecord.class);
        if (own != null) {
            connections.add(own);
        }
        component.getChildren().forEach(child -> collect(child, connections));
    }
}
