package com.timecontour.identity.internal.service;

import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.dto.EmailChangeRequest;
import com.timecontour.identity.internal.dto.LoginRequest;
import com.timecontour.identity.internal.dto.PasswordChangeRequest;
import com.timecontour.identity.internal.dto.RegistrationRequest;
import java.util.UUID;

public interface AuthService {

    /**
     * Validates account credentials and issues an access token.
     */
    AuthResponse login(LoginRequest request);

    /**
     * Creates a user account with the default system role and issues a token.
     */
    AuthResponse register(RegistrationRequest request);

    /**
     * Verifies the current password and replaces the password hash.
     */
    AuthResponse changePassword(UUID id, PasswordChangeRequest request);

    /**
     * Validates account credentials and changes the normalized email.
     */
    void changeEmail(UUID id, EmailChangeRequest request);
}
