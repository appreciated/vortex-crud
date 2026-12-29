package com.github.appreciated.vortex_crud.core.entity.data_store;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Runs operations across configured datastores that participate in the application's
 * Spring transaction manager.
 */
@Component
public final class VortexCrudTransactions {

    private final ObjectProvider<PlatformTransactionManager> transactionManagers;

    public VortexCrudTransactions(ObjectProvider<PlatformTransactionManager> transactionManagers) {
        this.transactionManagers = transactionManagers;
    }

    /**
     * Joins the current transaction or starts one. A runtime exception rolls back
     * participating datastore writes.
     */
    public <T> T execute(Supplier<T> operation) {
        return transaction().execute(status -> operation.get());
    }

    private TransactionTemplate transaction() {
        PlatformTransactionManager manager = transactionManagers.getIfUnique();
        if (manager == null) {
            throw new IllegalStateException("Vortex CRUD transactions require a unique or primary Spring transaction manager");
        }
        return new TransactionTemplate(manager);
    }

    public void executeWithoutResult(Runnable operation) {
        execute(() -> {
            operation.run();
            return null;
        });
    }

    /**
     * Reads and saves in a fresh serializable transaction so a concurrent write after the
     * comparison cannot be overwritten. Datastore hooks and workflows join this transaction.
     */
    public void updateFormRecord(BooleanSupplier unchanged, Runnable update) {
        TransactionTemplate transaction = transaction();
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
        try {
            transaction.executeWithoutResult(status -> {
                if (!unchanged.getAsBoolean()) {
                    throw HookValidationException.ofKey("form.notification.record-changed");
                }
                update.run();
            });
        } catch (RuntimeException failure) {
            if (isConcurrentWrite(failure)) {
                throw HookValidationException.ofKey("form.notification.record-changed");
            }
            throw failure;
        }
    }

    private boolean isConcurrentWrite(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConcurrencyFailureException) {
                return true;
            }
            if (cause instanceof SQLException sqlException && ("40001".equals(sqlException.getSQLState())
                    || isSqliteBusy(sqlException))) {
                return true;
            }
        }
        return false;
    }

    private boolean isSqliteBusy(SQLException failure) {
        // SQLite uses the low byte of its extended error code for SQLITE_BUSY.
        return failure.getClass().getName().equals("org.sqlite.SQLiteException")
                && (failure.getErrorCode() & 0xff) == 5;
    }

    /**
     * Runs something that can't be rolled back, such as sending an email, once the current transaction has been
     * committed. Without a transaction it runs right away.
     */
    public void afterCommit(Runnable operation) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            operation.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                operation.run();
            }
        });
    }
}
