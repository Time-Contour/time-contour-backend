package com.timecontour.identity.internal.dto;

import com.timecontour.identity.internal.config.PasswordLimits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailChangeRequest(
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank @Size(max = PasswordLimits.MAX_UTF8_BYTES) String currentPassword
) {
}
