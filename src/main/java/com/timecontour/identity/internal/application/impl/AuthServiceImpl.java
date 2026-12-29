package com.timecontour.identity.internal.application.impl;

import com.timecontour.identity.internal.dto.*;
import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.domain.User;
import com.timecontour.identity.internal.persistence.UserRepository;
import com.timecontour.identity.internal.application.AuthService;
import com.timecontour.identity.internal.application.TokenService;
import com.timecontour.identity.internal.application.exception.AccountException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

import static com.timecontour.identity.internal.application.exception.AccountException.Reason.EMAIL_ALREADY_USED;
import static com.timecontour.identity.internal.application.exception.AccountException.Reason.INVALID_INPUT;
import static com.timecontour.identity.internal.application.exception.AccountException.Reason.UNAUTHENTICATED;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    // Unknown accounts still incur the expensive password check.
    private final String dummyHash;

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

    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static void validatePassword(String password) {
        if (password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new AccountException(INVALID_INPUT,
                    "Пароль: минимум 12 символов, максимум 72 байта UTF-8.");
        }
    }

    private void verifyPassword(User user, String password) {
        String hash = user.getCredentials() == null ? dummyHash : user.getCredentials().getPasswordHash();
        if (password.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(password, hash) || user.getCredentials() == null) {
            throw new AccountException(UNAUTHENTICATED, "Неверная почта или пароль.");
        }
    }

    private void verifyCurrentPassword(User user, String password) {
        try {
            verifyPassword(user, password);
        } catch (AccountException ex) {
            throw new AccountException(INVALID_INPUT, "Текущий пароль указан неверно.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(normalizeEmail(request.email())).orElse(null);
        if (user == null) {
            String candidate = request.password().getBytes(StandardCharsets.UTF_8).length > 72
                    ? "invalid" : request.password();
            passwordEncoder.matches(candidate, dummyHash);
            throw new AccountException(UNAUTHENTICATED, "Неверная почта или пароль.");
        }
        verifyPassword(user, request.password());
        return tokenService.issue(user);
    }

    @Override
    @Transactional
    public AuthResponse register(RegistrationRequest request) {
        validatePassword(request.password());
        String email = normalizeEmail(request.email());
        if (userRepository.findByEmail(email).isPresent()) {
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
        if (userRepository.findByEmail(email).filter(other -> !other.getId().equals(id)).isPresent()) {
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
