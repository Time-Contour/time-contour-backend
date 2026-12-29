package com.timecontour.identity.internal.service;

import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.entity.User;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

public interface TokenService {

    AuthResponse issue(User user);

    UsernamePasswordAuthenticationToken verify(String token);
}
