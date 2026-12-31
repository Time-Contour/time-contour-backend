package com.timecontour.notifications.internal.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

/** Идентификаторы показанных пользователю уведомлений. */
@Schema(example = """
    {"ids":["123e4567-e89b-12d3-a456-426614174000"]}
    """)
public record ReadNotificationsRequest(@NotEmpty @Size(max = 100) Set<@NotNull UUID> ids) {
}
