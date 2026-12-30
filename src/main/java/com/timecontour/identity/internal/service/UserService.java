package com.timecontour.identity.internal.service;

import com.timecontour.identity.internal.dto.ProfileUpdateRequest;
import com.timecontour.identity.internal.dto.UserResponseDto;

import java.util.UUID;

public interface UserService {

    /**
     * Возвращает профиль текущего аутентифицированного пользователя.
     */
    UserResponseDto getCurrentUser(UUID id);

    /**
     * Обновляет редактируемые поля профиля текущего пользователя.
     */
    UserResponseDto updateProfile(UUID id, ProfileUpdateRequest request);

    /**
     * Удаляет текущую учётную запись и публикует событие её удаления.
     */
    void deleteAccount(UUID userId);
}
