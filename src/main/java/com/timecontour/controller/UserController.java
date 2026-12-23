package com.timecontour.controller;

import com.timecontour.dto.AuthRequests;
import com.timecontour.dto.AuthResponse;
import com.timecontour.dto.UserResponseDto;
import com.timecontour.service.AuthService;
import com.timecontour.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users/me")
public class UserController {

    private final UserService userService;
    private final AuthService authService;

    @GetMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<UserResponseDto> me(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(userService.getCurrentUser(userId));
    }

    @PatchMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<UserResponseDto> profile(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody AuthRequests.Profile request
    ) {
        return ResponseEntity.ok(userService.updateProfile(userId, request));
    }

    @PutMapping("/email")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<Void> email(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody AuthRequests.EmailChange request
    ) {
        authService.changeEmail(userId, request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/password")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<AuthResponse> password(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody AuthRequests.PasswordChange request
    ) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(authService.changePassword(userId, request));
    }
}
