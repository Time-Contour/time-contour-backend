package com.timecontour.projects.api;

import java.util.UUID;

/**
 * Проверка зависимой истории перед удалением участника проекта.
 */
public record BeforeMemberDelete(UUID projectId, UUID memberId) {
}
