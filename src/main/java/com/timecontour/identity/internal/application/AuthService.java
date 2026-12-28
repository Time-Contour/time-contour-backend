package com.timecontour.identity.internal.application;

import com.timecontour.identity.internal.dto.*;
import com.timecontour.identity.internal.dto.AuthResponse;

import java.util.UUID;

public interface AuthService {

    AuthResponse login(LoginRequest request);

    AuthResponse register(RegistrationRequest request);

    AuthResponse changePassword(UUID id, PasswordChangeRequest request);

    void changeEmail(UUID id, EmailChangeRequest request);
}
