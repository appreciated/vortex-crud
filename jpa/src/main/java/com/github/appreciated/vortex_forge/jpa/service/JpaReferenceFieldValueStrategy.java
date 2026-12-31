package com.github.appreciated.vortex_forge.jpa.service;

import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import org.springframework.stereotype.Component;

/**
 * JPA implementation of ReferenceFieldValueStrategy.
 * JPA uses entity objects for foreign key fields, not IDs.
 */
@Component
public class JpaReferenceFieldValueStrategy implements ReferenceFieldValueStrategy {

    @Override
    public Object prepareValueForEntity(Object entityValue, Object idValue, VortexDataStoreUtilStrategy dataStoreUtil) {
        // JPA expects entity objects, not IDs
        return entityValue;
    }

    @Override
    public Object getReferencedId(Object value, VortexDataStoreUtilStrategy dataStoreUtil) {
        String id = dataStoreUtil.getId(value);
        return id == null ? null : parseId(id);
    }

    @Override
    public ValueHolder processIncomingValue(Object value, VortexDataStore<?, ?> dataStore, VortexDataStoreUtilStrategy dataStoreUtil) {
        if (value == null) {
            return new ValueHolder(null, null);
        }

        // In JPA, incoming value is an entity object
        // Extract the ID and reload the entity to ensure consistency with data provider
        Object idValue = getReferencedId(value, dataStoreUtil);
        if (idValue != null) {
            // Reload entity from datastore to ensure it's fresh and compatible with data provider
            Object reloadedEntity = dataStore.getRecordById(idValue);
            return new ValueHolder(reloadedEntity, idValue);
        }

        return new ValueHolder(null, null);
    }

    private Object parseId(String idString) {
        try {
            return Integer.valueOf(idString);
        } catch (NumberFormatException e) {
            try {
                return Long.valueOf(idString);
            } catch (NumberFormatException ex) {
                return idString;
            }
        }
    }
}
