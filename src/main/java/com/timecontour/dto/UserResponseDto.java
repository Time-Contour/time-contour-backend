package com.timecontour.dto;

import java.time.Instant;

public record UserResponseDto(
        String email,
        String firstName,
        String lastName,
        Instant createdAt
) {
}