package com.github.appreciated.vortex_forge.jpa.service;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.config.model.ManyToMany;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.ManyToManyPersistenceStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * JPA implementation of the ManyToManyPersistenceStrategy.
 * Uses reflection to work with model classes directly instead of GenericEntity.
 *
 * @param <DataStoreId> The model class type
 */
@Component
public class JpaManyToManyPersistenceStrategy<DataStoreId> implements ManyToManyPersistenceStrategy<DataStoreId, String, JpaRepository<?, ?>> {

    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final ReflectionService<String> reflectionService;
    /** Relations that are loaded on demand can only be read within a transaction. */
    private final VortexTransactions transactions;

    public JpaManyToManyPersistenceStrategy(VortexDataStoreUtilStrategy dataStoreUtil, ReflectionService<String> reflectionService, VortexTransactions transactions) {
        this.dataStoreUtil = dataStoreUtil;
        this.reflectionService = reflectionService;
        this.transactions = transactions;
    }

    @Override
    public java.util.Collection<DataStoreId> resolveManyToMany(VortexDataStore<String, ?> targetDataStore, ManyToMany<DataStoreId, String, JpaRepository<?, ?>> manyToMany, Object sourceId) {
        if (sourceId == null) {
            return List.of();
        }

        return transactions.execute(() -> {
            Object entity = targetDataStore.getRecordById(sourceId);
            java.util.Collection<DataStoreId> collection = entity == null ? null
                    : (java.util.Collection<DataStoreId>) reflectionService.getValue(entity, manyToMany.referenceField(null));
            return collection == null ? List.of() : List.copyOf(collection);
        });
    }

    @Override
    public void insert(Object sourceId, List<Object> targetObjects, ManyToMany<DataStoreId, String, JpaRepository<?, ?>> manyToMany) {
        if (sourceId == null || targetObjects == null || targetObjects.isEmpty()) {
            return;
        }

        JpaRepository<Object, Object> repository = (JpaRepository<Object, Object>) manyToMany.datastore();
        transactions.executeWithoutResult(() -> {
            Object sourceEntity = repository.findById(sourceId).orElseThrow(() -> new RuntimeException("Source entity not found"));
            reflectionService.addAll(sourceEntity, manyToMany.referenceField(null), targetObjects);
            repository.save(sourceEntity);
        });
    }

    @Override
    public void deleteAll(Object sourceId, List<Object> targetObjects, ManyToMany<DataStoreId, String, JpaRepository<?, ?>> manyToMany) {
        if (sourceId == null || targetObjects == null || targetObjects.isEmpty()) {
            return;
        }

        JpaRepository<Object, Object> repository = (JpaRepository<Object, Object>) manyToMany.datastore();
        transactions.executeWithoutResult(() -> {
            Object sourceEntity = repository.findById(sourceId).orElseThrow(() -> new RuntimeException("Source entity not found"));
            var connected = (java.util.Collection<?>) reflectionService.getValue(sourceEntity, manyToMany.referenceField(null));
            // They were read earlier, so they are other objects than the connected ones
            var ids = targetObjects.stream().map(this::getObjectId).toList();
            List<?> removed = connected == null ? List.of() : connected.stream().filter(target -> ids.contains(getObjectId(target))).toList();
            reflectionService.removeAll(sourceEntity, manyToMany.referenceField(null), removed);
            repository.save(sourceEntity);
        });
    }

    @Override
    public String getObjectId(Object object) {
        return dataStoreUtil.getId(object);
    }
}
