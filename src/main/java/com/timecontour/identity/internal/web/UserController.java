package com.timecontour.identity.internal.web;

import com.timecontour.identity.internal.dto.AuthRequests;
import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.dto.UserResponseDto;
import com.timecontour.identity.internal.application.AuthService;
import com.timecontour.identity.internal.application.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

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

    @DeleteMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<Void> deleteAccount(@AuthenticationPrincipal UUID userId) {
        userService.deleteAccount(userId);
        return ResponseEntity.noContent().build();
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
