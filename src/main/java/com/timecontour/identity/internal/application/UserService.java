package com.timecontour.identity.internal.application;

import com.timecontour.identity.internal.dto.*;
import com.timecontour.identity.internal.dto.UserResponseDto;

import java.util.UUID;

public interface UserService {

    UserResponseDto getCurrentUser(UUID id);

    UserResponseDto updateProfile(UUID id, ProfileUpdateRequest request);

    void deleteAccount(UUID userId);
}
