package com.timecontour.identity.internal.service.impl;

import com.timecontour.identity.api.UserDeleted;
import com.timecontour.identity.internal.dto.ProfileUpdateRequest;
import com.timecontour.identity.internal.dto.UserResponseDto;
import com.timecontour.identity.internal.entity.User;
import com.timecontour.identity.internal.mapper.UserMapper;
import com.timecontour.identity.internal.repository.UserRepository;
import com.timecontour.identity.internal.service.UserService;
import com.timecontour.identity.internal.service.exception.AccountException;

import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.timecontour.identity.internal.service.exception.AccountException.Reason.UNAUTHENTICATED;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    private final UserMapper userMapper;

    private final ApplicationEventPublisher eventPublisher;

    /**
     * Возвращает профиль текущего аутентифицированного пользователя.
     */
    @Override
    @Transactional(readOnly = true)
    public UserResponseDto getCurrentUser(UUID id) {
        return userMapper.toDto(userRepository.findById(id)
            .orElseThrow(() -> new AccountException(UNAUTHENTICATED, "Требуется авторизация.")));
    }

    /**
     * Обновляет редактируемые поля профиля текущего пользователя.
     */
    @Override
    @Transactional
    public UserResponseDto updateProfile(UUID id, ProfileUpdateRequest request) {
        User user = userRepository.findById(id)
            .orElseThrow(() -> new AccountException(UNAUTHENTICATED, "Требуется авторизация."));
        user.updateProfile(request.firstName(), request.lastName());
        userRepository.save(user);
        return userMapper.toDto(user);
    }

    /**
     * Удаляет текущую учётную запись и публикует событие её удаления.
     */
    @Override
    @Transactional
    public void deleteAccount(UUID userId) {
        userRepository.findById(userId).ifPresent(user -> {
            userRepository.delete(user);
            eventPublisher.publishEvent(new UserDeleted(userId));
        });
    }
}
