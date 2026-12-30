package com.timecontour.identity.internal.dto;

import com.timecontour.identity.internal.config.PasswordLimits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(
    @NotBlank @Size(max = PasswordLimits.MAX_UTF8_BYTES) String currentPassword,
    @NotBlank @Size(min = PasswordLimits.MIN_CHARACTERS, max = PasswordLimits.MAX_UTF8_BYTES) String newPassword
) {
}
