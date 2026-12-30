package com.timecontour.identity.api;

import java.util.UUID;

/**
 * Публикуется внутри транзакции учётной записи, чтобы другие модули могли удалить принадлежащие ей данные.
 */
public record UserDeleted(UUID userId) {
}
