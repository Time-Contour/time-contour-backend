package com.timecontour.identity.internal.controller;

import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.dto.EmailChangeRequest;
import com.timecontour.identity.internal.dto.PasswordChangeRequest;
import com.timecontour.identity.internal.dto.ProfileUpdateRequest;
import com.timecontour.identity.internal.dto.UserResponseDto;
import com.timecontour.identity.internal.service.AuthService;
import com.timecontour.identity.internal.service.UserService;
import jakarta.validation.Valid;

import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users/me")
public class UserController {

    private final UserService userService;

    private final AuthService authService;

    /**
     * Возвращает сведения об аутентифицированном пользователе.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<UserResponseDto> me(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(userService.getCurrentUser(userId));
    }

    /**
     * Обновляет имя и фамилию аутентифицированного пользователя и возвращает актуальный профиль.
     */
    @PatchMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<UserResponseDto> profile(
        @AuthenticationPrincipal UUID userId,
        @Valid @RequestBody ProfileUpdateRequest request
    ) {
        return ResponseEntity.ok(userService.updateProfile(userId, request));
    }

    /**
     * Удаляет текущую учётную запись и публикует событие её удаления.
     */
    @DeleteMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<Void> deleteAccount(@AuthenticationPrincipal UUID userId) {
        userService.deleteAccount(userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Обрабатывает запрос аутентифицированного пользователя на смену электронной почты.
     */
    @PutMapping("/email")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<Void> email(
        @AuthenticationPrincipal UUID userId,
        @Valid @RequestBody EmailChangeRequest request
    ) {
        authService.changeEmail(userId, request);
        return ResponseEntity.noContent().build();
    }

    /**
     * Обрабатывает запрос аутентифицированного пользователя на смену пароля.
     */
    @PutMapping("/password")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<AuthResponse> password(
        @AuthenticationPrincipal UUID userId,
        @Valid @RequestBody PasswordChangeRequest request
    ) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(authService.changePassword(userId, request));
    }
}
