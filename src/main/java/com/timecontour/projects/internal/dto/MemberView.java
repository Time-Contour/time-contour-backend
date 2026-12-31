package com.timecontour.projects.internal.dto;

import com.timecontour.projects.api.Role;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record MemberView(UUID id, UUID userId, String name, Role role, UUID departmentId, UUID supervisorMemberId,
                         boolean editable,
                         @Schema(description = "Почта доступна пользователям с правом поиска кандидатов", nullable = true)
                         String email) {
}
