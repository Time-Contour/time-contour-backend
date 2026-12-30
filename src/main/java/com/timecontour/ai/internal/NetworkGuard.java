package com.timecontour.ai.internal;

import org.springframework.transaction.support.TransactionSynchronizationManager;

public final class NetworkGuard {
    /**
     * Запрещает создание экземпляра класса проверки сетевых вызовов.
     */
    private NetworkGuard() {
    }

    /**
     * Запрещает сетевые вызовы AI при активной транзакции базы данных.
     */
    public static void check() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("AI нельзя вызывать внутри транзакции");
        }
    }
}
