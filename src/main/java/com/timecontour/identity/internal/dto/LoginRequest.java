package com.timecontour.identity.internal.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.timecontour.identity.internal.config.PasswordLimits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(example = """
    {"email":"manager@time-contour.local","password":"DemoPassword!2026"}
    """)
public record LoginRequest(
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank @Size(max = PasswordLimits.MAX_UTF8_BYTES) String password
) {
}
