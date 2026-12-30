package com.timecontour.tasks.api;

import java.util.UUID;

/**
 * Событие проверки зависимостей перед удалением задачи в текущей транзакции.
 */
public record BeforeTaskDelete(UUID projectId, UUID taskId) {
}
