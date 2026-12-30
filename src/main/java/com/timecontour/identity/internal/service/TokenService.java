package com.timecontour.identity.internal.service;

import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.entity.User;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

public interface TokenService {

    /**
     * Выдаёт токен аутентификации учётной записи.
     */
    AuthResponse issue(User user);

    /**
     * Проверяет подпись токена и формирует объект аутентификации.
     */
    UsernamePasswordAuthenticationToken verify(String token);
}
