package com.timecontour.service;

import com.timecontour.dto.AuthRequests;
import com.timecontour.dto.AuthResponse;

import java.util.UUID;

public interface AuthService {

    AuthResponse login(AuthRequests.Login request);

    AuthResponse register(AuthRequests.Register request);

    AuthResponse changePassword(UUID id, AuthRequests.PasswordChange request);

    void changeEmail(UUID id, AuthRequests.EmailChange request);
}
