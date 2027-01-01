package com.github.appreciated.vortex_forge.test.jpa.unit;

import com.github.appreciated.vortex_forge.core.config.model.ManyToMany;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.jpa.service.JpaManyToMany;
import com.github.appreciated.vortex_forge.jpa.service.JpaManyToManyPersistenceStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class JpaManyToManyPersistenceStrategyTest {

    private VortexDataStoreUtilStrategy dataStoreUtil;
    private ReflectionService<String> reflectionService;
    private JpaRepository<Object, Object> repository;
    private JpaManyToManyPersistenceStrategy<Object> strategy;
    private ManyToMany<Object, String, JpaRepository<?, ?>> manyToMany;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        dataStoreUtil = mock(VortexDataStoreUtilStrategy.class);
        reflectionService = mock(ReflectionService.class);
        repository = mock(JpaRepository.class);

        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenAnswer(inv -> new SimpleTransactionStatus());
        ObjectProvider<PlatformTransactionManager> provider = mock(ObjectProvider.class);
        when(provider.getIfUnique()).thenReturn(tm);

        strategy = new JpaManyToManyPersistenceStrategy<>(dataStoreUtil, reflectionService, new VortexTransactions(provider));
        manyToMany = new JpaManyToMany<>(repository, "tags");
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolveManyToManyHandlesNullMissingAndPopulatedCollections() {
        VortexDataStore<String, Object> targetStore = mock(VortexDataStore.class);

        assertTrue(strategy.resolveManyToMany(targetStore, manyToMany, null).isEmpty());
        verifyNoInteractions(targetStore);

        when(targetStore.getRecordById(1)).thenReturn(null);
        assertTrue(strategy.resolveManyToMany(targetStore, manyToMany, 1).isEmpty());

        Object entityWithNull = new Object();
        when(targetStore.getRecordById(2)).thenReturn(entityWithNull);
        when(reflectionService.getValue(entityWithNull, "tags")).thenReturn(null);
        assertTrue(strategy.resolveManyToMany(targetStore, manyToMany, 2).isEmpty());

        Object entityWithTags = new Object();
        when(targetStore.getRecordById(3)).thenReturn(entityWithTags);
        when(reflectionService.getValue(entityWithTags, "tags")).thenReturn(new ArrayList<>(List.of("A", "B")));
        assertEquals(List.of("A", "B"), List.copyOf(strategy.resolveManyToMany(targetStore, manyToMany, 3)));
    }

    @Test
    void insertGuardsEmptyAddsToCollectionSavesAndThrowsWhenMissing() {
        strategy.insert(null, List.of("A"), manyToMany);
        strategy.insert(1, null, manyToMany);
        strategy.insert(1, List.of(), manyToMany);
        verifyNoInteractions(repository);

        Object source = new Object();
        when(repository.findById(1)).thenReturn(Optional.of(source));
        strategy.insert(1, List.of("A", "B"), manyToMany);
        verify(reflectionService).addAll(source, "tags", List.of("A", "B"));
        verify(repository).save(source);

        when(repository.findById(99)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> strategy.insert(99, List.of("A"), manyToMany));
    }

    @Test
    void deleteAllGuardsEmptyRemovesFromCollectionSavesAndThrowsWhenMissing() {
        strategy.deleteAll(null, List.of("A"), manyToMany);
        strategy.deleteAll(1, null, manyToMany);
        strategy.deleteAll(1, List.of(), manyToMany);
        verifyNoInteractions(repository);

        Object source = new Object();
        when(repository.findById(1)).thenReturn(Optional.of(source));
        Object connected = new Object();
        Object other = new Object();
        Object readEarlier = new Object();
        when(reflectionService.getValue(source, "tags")).thenReturn(List.of(connected, other));
        when(dataStoreUtil.getId(connected)).thenReturn("7");
        when(dataStoreUtil.getId(readEarlier)).thenReturn("7");
        when(dataStoreUtil.getId(other)).thenReturn("8");
        strategy.deleteAll(1, List.of(readEarlier), manyToMany);
        verify(reflectionService).removeAll(source, "tags", List.of(connected));
        verify(repository).save(source);

        when(repository.findById(99)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> strategy.deleteAll(99, List.of("A"), manyToMany));
    }

    @Test
    void getObjectIdDelegatesToUtil() {
        Object entity = new Object();
        when(dataStoreUtil.getId(entity)).thenReturn("42");
        assertEquals("42", strategy.getObjectId(entity));
    }
}
