package com.github.appreciated.vortex_crud.core.entity.data_store;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class VortexCrudTransactionsTest {

    @AfterEach
    void cleanupSync() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void executeCommitsAndRollsBackOnException() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenAnswer(inv -> new SimpleTransactionStatus());

        VortexCrudTransactions tx = new VortexCrudTransactions(providerOf(tm));
        assertEquals("ok", tx.execute(() -> "ok"));
        verify(tm).commit(any(TransactionStatus.class));

        AtomicBoolean ran = new AtomicBoolean(false);
        tx.executeWithoutResult(() -> ran.set(true));
        assertTrue(ran.get());

        assertThrows(IllegalStateException.class, () -> tx.execute(() -> {
            throw new IllegalStateException("boom");
        }));
        verify(tm).rollback(any(TransactionStatus.class));
    }

    @Test
    void missingTransactionManagerThrowsClearError() {
        VortexCrudTransactions tx = new VortexCrudTransactions(providerOf(null));
        assertThrows(IllegalStateException.class, () -> tx.execute(() -> "x"));
    }

    @Test
    void updateFormRecordEnforcesSerializableRequiresNewAndDetectsConcurrentWrites() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        AtomicReference<TransactionDefinition> capturedDef = new AtomicReference<>();
        when(tm.getTransaction(any())).thenAnswer(inv -> {
            capturedDef.set(inv.getArgument(0));
            return new SimpleTransactionStatus();
        });

        VortexCrudTransactions tx = new VortexCrudTransactions(providerOf(tm));

        // Happy path
        AtomicBoolean updated = new AtomicBoolean(false);
        tx.updateFormRecord(() -> true, () -> updated.set(true));
        assertTrue(updated.get());
        assertEquals(TransactionDefinition.PROPAGATION_REQUIRES_NEW, capturedDef.get().getPropagationBehavior());
        assertEquals(TransactionDefinition.ISOLATION_SERIALIZABLE, capturedDef.get().getIsolationLevel());

        // Record changed before save -> HookValidationException and update not invoked
        AtomicBoolean skippedUpdate = new AtomicBoolean(false);
        HookValidationException changed = assertThrows(HookValidationException.class,
                () -> tx.updateFormRecord(() -> false, () -> skippedUpdate.set(true)));
        assertFalse(skippedUpdate.get());
        assertEquals("form.notification.record-changed", changed.getMessage());

        // Spring ConcurrencyFailureException -> translated to HookValidationException
        HookValidationException conc = assertThrows(HookValidationException.class,
                () -> tx.updateFormRecord(() -> true, () -> {
                    throw new OptimisticLockingFailureException("stale");
                }));
        assertEquals("form.notification.record-changed", conc.getMessage());

        // SQL serialization failure (SQLState 40001) -> translated to HookValidationException
        HookValidationException sql40001 = assertThrows(HookValidationException.class,
                () -> tx.updateFormRecord(() -> true, () -> {
                    throw new RuntimeException(new SQLException("serialization failure", "40001"));
                }));
        assertEquals("form.notification.record-changed", sql40001.getMessage());

        // Unrelated RuntimeException -> rethrown as-is
        IllegalArgumentException other = assertThrows(IllegalArgumentException.class,
                () -> tx.updateFormRecord(() -> true, () -> {
                    throw new IllegalArgumentException("validation bug");
                }));
        assertEquals("validation bug", other.getMessage());

        // Non-40001 SQLException -> rethrown as-is
        RuntimeException otherSql = assertThrows(RuntimeException.class,
                () -> tx.updateFormRecord(() -> true, () -> {
                    throw new RuntimeException(new SQLException("syntax", "42601"));
                }));
        assertInstanceOf(SQLException.class, otherSql.getCause());
    }

    @Test
    void afterCommitRunsImmediatelyWithoutSyncAndDefersWithActiveSync() {
        VortexCrudTransactions tx = new VortexCrudTransactions(providerOf(null));

        List<String> events = new ArrayList<>();
        tx.afterCommit(() -> events.add("immediate"));
        assertEquals(List.of("immediate"), events);

        TransactionSynchronizationManager.initSynchronization();
        tx.afterCommit(() -> events.add("deferred"));
        assertEquals(List.of("immediate"), events);

        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        assertEquals(List.of("immediate", "deferred"), events);
    }

    @SuppressWarnings("unchecked")
    private ObjectProvider<PlatformTransactionManager> providerOf(PlatformTransactionManager manager) {
        ObjectProvider<PlatformTransactionManager> provider = mock(ObjectProvider.class);
        when(provider.getIfUnique()).thenReturn(manager);
        return provider;
    }
}
