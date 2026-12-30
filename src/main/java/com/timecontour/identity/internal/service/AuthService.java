package com.timecontour.identity.internal.service;

import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.dto.EmailChangeRequest;
import com.timecontour.identity.internal.dto.LoginRequest;
import com.timecontour.identity.internal.dto.PasswordChangeRequest;
import com.timecontour.identity.internal.dto.RegistrationRequest;

import java.util.UUID;

public interface AuthService {

    /**
     * Проверяет учётные данные и выдаёт токен доступа.
     */
    AuthResponse login(LoginRequest request);

    /**
     * Создаёт учётную запись с системной ролью по умолчанию и выдаёт токен.
     */
    AuthResponse register(RegistrationRequest request);

    /**
     * Проверяет текущий пароль и заменяет его хеш.
     */
    AuthResponse changePassword(UUID id, PasswordChangeRequest request);

    /**
     * Проверяет учётные данные и изменяет нормализованный адрес электронной почты.
     */
    void changeEmail(UUID id, EmailChangeRequest request);
}
