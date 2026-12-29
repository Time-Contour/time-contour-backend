package com.timecontour.identity.internal.service;

import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.entity.User;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

public interface TokenService {

    /**
     * Issues an authenticated session token for the account.
     */
    AuthResponse issue(User user);

    /**
     * Validates the signed token and constructs authentication.
     */
    UsernamePasswordAuthenticationToken verify(String token);
}
