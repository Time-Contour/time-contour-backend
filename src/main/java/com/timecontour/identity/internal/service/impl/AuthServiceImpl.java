package com.timecontour.identity.internal.service.impl;

import com.timecontour.identity.internal.config.PasswordLimits;
import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.dto.EmailChangeRequest;
import com.timecontour.identity.internal.dto.LoginRequest;
import com.timecontour.identity.internal.dto.PasswordChangeRequest;
import com.timecontour.identity.internal.dto.RegistrationRequest;
import com.timecontour.identity.internal.entity.User;
import com.timecontour.identity.internal.repository.UserRepository;
import com.timecontour.identity.internal.service.AuthService;
import com.timecontour.identity.internal.service.TokenService;
import com.timecontour.identity.internal.service.exception.AccountException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.timecontour.identity.internal.service.exception.AccountException.Reason.EMAIL_ALREADY_USED;
import static com.timecontour.identity.internal.service.exception.AccountException.Reason.INVALID_INPUT;
import static com.timecontour.identity.internal.service.exception.AccountException.Reason.UNAUTHENTICATED;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final TokenService tokenService;

    // Даже для несуществующей учётной записи выполняется ресурсоёмкая проверка пароля.
    private final String dummyHash;

    /**
     * Инициализирует сервис аутентификации и подготавливает вспомогательный хеш для проверки неизвестных пользователей.
     */
    public AuthServiceImpl(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        TokenService tokenService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Нормализует адрес электронной почты для хранения и поиска.
     */
    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * Проверяет соответствие пароля установленным требованиям.
     */
    private static void validatePassword(String password) {
        if (password.length() < PasswordLimits.MIN_CHARACTERS || password.getBytes(StandardCharsets.UTF_8).length > PasswordLimits.MAX_UTF8_BYTES) {
            throw new AccountException(INVALID_INPUT,
                "Пароль: минимум %d символов, максимум %d байта UTF-8."
                    .formatted(PasswordLimits.MIN_CHARACTERS, PasswordLimits.MAX_UTF8_BYTES));
        }
    }

    /**
     * Сверяет переданный пароль с сохранённым хешем.
     */
    private void verifyPassword(User user, String password) {
        String hash = user.getCredentials() == null ? dummyHash : user.getCredentials().getPasswordHash();
        if (password.getBytes(StandardCharsets.UTF_8).length > PasswordLimits.MAX_UTF8_BYTES
            || !passwordEncoder.matches(password, hash) || user.getCredentials() == null) {
            throw new AccountException(UNAUTHENTICATED, "Неверная почта или пароль.");
        }
    }

    /**
     * Проверяет текущий пароль перед изменением конфиденциальных данных учётной записи.
     */
    private void verifyCurrentPassword(User user, String password) {
        try {
            verifyPassword(user, password);
        } catch (AccountException ex) {
            throw new AccountException(INVALID_INPUT, "Текущий пароль указан неверно.");
        }
    }

    /**
     * Проверяет учётные данные и выдаёт токен доступа.
     */
    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(normalizeEmail(request.email())).orElse(null);
        if (user == null) {
            String candidate = request.password().getBytes(StandardCharsets.UTF_8).length > PasswordLimits.MAX_UTF8_BYTES
                ? "invalid" : request.password();
            passwordEncoder.matches(candidate, dummyHash);
            throw new AccountException(UNAUTHENTICATED, "Неверная почта или пароль.");
        }
        verifyPassword(user, request.password());
        return tokenService.issue(user);
    }

    /**
     * Создаёт учётную запись с системной ролью по умолчанию и выдаёт токен.
     */
    @Override
    @Transactional
    public AuthResponse register(RegistrationRequest request) {
        validatePassword(request.password());
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new AccountException(EMAIL_ALREADY_USED, "Этот адрес уже используется.");
        }
        User user = User.builder()
            .email(email)
            .firstName(request.firstName().strip())
            .lastName(request.lastName().strip())
            .passwordHash(passwordEncoder.encode(request.password()))
            .build();
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new AccountException(EMAIL_ALREADY_USED, "Этот адрес уже используется.");
        }
        return tokenService.issue(user);
    }

    /**
     * Проверяет текущий пароль и заменяет его хеш.
     */
    @Override
    @Transactional
    public AuthResponse changePassword(UUID id, PasswordChangeRequest request) {
        User user = userRepository.findWithCredentialsAndRolesById(id)
            .orElseThrow(() -> new AccountException(UNAUTHENTICATED, "Требуется авторизация."));
        verifyCurrentPassword(user, request.currentPassword());
        validatePassword(request.newPassword());
        user.getCredentials().changePasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        return tokenService.issue(user);
    }

    /**
     * Проверяет учётные данные и изменяет нормализованный адрес электронной почты.
     */
    @Override
    @Transactional
    public void changeEmail(UUID id, EmailChangeRequest request) {
        User user = userRepository.findWithCredentialsAndRolesById(id)
            .orElseThrow(() -> new AccountException(UNAUTHENTICATED, "Требуется авторизация."));
        verifyCurrentPassword(user, request.currentPassword());
        String email = normalizeEmail(request.email());
        if (email.equals(user.getEmail())) {
            return;
        }
        if (userRepository.existsByEmailAndIdNot(email, id)) {
            throw new AccountException(EMAIL_ALREADY_USED, "Этот адрес уже используется.");
        }
        user.changeEmail(email);
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new AccountException(EMAIL_ALREADY_USED, "Этот адрес уже используется.");
        }
    }
}
