package com.timecontour.identity.internal.dto;

import com.timecontour.identity.internal.config.PasswordLimits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistrationRequest(
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank @Size(min = PasswordLimits.MIN_CHARACTERS, max = PasswordLimits.MAX_UTF8_BYTES) String password,
    @NotBlank @Size(max = 100) String firstName,
    @NotBlank @Size(max = 100) String lastName
) {
}
