package com.timecontour.ai.internal;

import org.springframework.transaction.support.TransactionSynchronizationManager;

public final class NetworkGuard {
    private NetworkGuard() {
    }

    /**
     * Rejects AI network access while a database transaction is active.
     */
    public static void check() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("AI нельзя вызывать внутри транзакции");
        }
    }
}
