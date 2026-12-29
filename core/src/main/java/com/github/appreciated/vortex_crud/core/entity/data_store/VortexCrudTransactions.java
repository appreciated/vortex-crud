package com.github.appreciated.vortex_crud.core.entity.data_store;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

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
        PlatformTransactionManager manager = transactionManagers.getIfUnique();
        if (manager == null) {
            throw new IllegalStateException("Vortex CRUD transactions require a unique or primary Spring transaction manager");
        }
        return new TransactionTemplate(manager).execute(status -> operation.get());
    }

    public void executeWithoutResult(Runnable operation) {
        execute(() -> {
            operation.run();
            return null;
        });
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
