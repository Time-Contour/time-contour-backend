package com.timecontour.identity.internal.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record UserResponseDto(
    UUID id,
    String email,
    String firstName,
    String lastName,
    Instant createdAt,
    Set<String> roleNames
) {
}
