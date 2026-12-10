package com.timecontour.service;

import com.timecontour.dto.AuthResponse;
import com.timecontour.entity.User;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

public interface TokenService {

    AuthResponse issue(User user);

    UsernamePasswordAuthenticationToken verify(String token);
}
