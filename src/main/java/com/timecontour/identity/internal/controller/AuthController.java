package com.timecontour.identity.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.dto.LoginRequest;
import com.timecontour.identity.internal.dto.RegistrationRequest;
import com.timecontour.identity.internal.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Авторизация")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * Проверяет учётные данные и выдаёт токен доступа.
     */
    @Operation(summary = "Проверяет учётные данные и выдаёт токен доступа")
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(authService.login(request));
    }

    /**
     * Создаёт учётную запись с системной ролью по умолчанию и выдаёт токен.
     */
    @Operation(summary = "Создаёт учётную запись с системной ролью по умолчанию и выдаёт токен")
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .cacheControl(CacheControl.noStore())
            .body(authService.register(request));
    }
}
