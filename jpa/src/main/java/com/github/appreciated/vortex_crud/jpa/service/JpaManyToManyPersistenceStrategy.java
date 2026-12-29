package com.github.appreciated.vortex_crud.jpa.service;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.config.model.ManyToMany;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.ManyToManyPersistenceStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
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

    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final ReflectionService<String> reflectionService;
    /** Relations that are loaded on demand can only be read within a transaction. */
    private final VortexCrudTransactions transactions;

    public JpaManyToManyPersistenceStrategy(VortexCrudDataStoreUtilStrategy dataStoreUtil, ReflectionService<String> reflectionService, VortexCrudTransactions transactions) {
        this.dataStoreUtil = dataStoreUtil;
        this.reflectionService = reflectionService;
        this.transactions = transactions;
    }

    @Override
    public java.util.Collection<DataStoreId> resolveManyToMany(VortexCrudDataStore<String, ?> targetDataStore, ManyToMany<DataStoreId, String, JpaRepository<?, ?>> manyToMany, Object sourceId) {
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
            reflectionService.removeAll(sourceEntity, manyToMany.referenceField(null), targetObjects);
            repository.save(sourceEntity);
        });
    }

    @Override
    public String getObjectId(Object object) {
        return dataStoreUtil.getId(object);
    }
}
