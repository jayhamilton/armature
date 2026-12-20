package com.addf.backend.armature.board.internal;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

/**
 * The transaction manager of the in memory profile (SPEC-INC-02, decision 8). There is nothing to
 * commit or roll back, but a transaction still opens and closes, so listeners that run after commit
 * ({@code @TransactionalEventListener}, Modulith's {@code @ApplicationModuleListener}) behave the same
 * as on the {@code postgres} profile, where Spring Data JDBC's manager takes its place.
 */
@Component
@Profile("!postgres")
class SynchronizationOnlyTransactionManager extends AbstractPlatformTransactionManager {

    SynchronizationOnlyTransactionManager() {
        setTransactionSynchronization(SYNCHRONIZATION_ALWAYS);
    }

    @Override
    protected Object doGetTransaction() {
        return new Object();
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {
        // Nothing to open: the in memory repository saves at once.
    }

    @Override
    protected void doCommit(DefaultTransactionStatus status) {
        // Nothing to write.
    }

    @Override
    protected void doRollback(DefaultTransactionStatus status) {
        // Nothing to undo; a save that failed changed nothing.
    }
}
