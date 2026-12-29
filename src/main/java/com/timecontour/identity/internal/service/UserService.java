package com.timecontour.identity.internal.service;

import com.timecontour.identity.internal.dto.ProfileUpdateRequest;
import com.timecontour.identity.internal.dto.UserResponseDto;
import java.util.UUID;

public interface UserService {

    /**
     * Returns the profile of the currently authenticated user.
     */
    UserResponseDto getCurrentUser(UUID id);

    /**
     * Updates the editable fields of the current user profile.
     */
    UserResponseDto updateProfile(UUID id, ProfileUpdateRequest request);

    /**
     * Deletes the current account and publishes its deletion event.
     */
    void deleteAccount(UUID userId);
}
