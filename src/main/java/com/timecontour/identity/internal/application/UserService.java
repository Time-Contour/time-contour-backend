package com.timecontour.identity.internal.application;

import com.timecontour.identity.internal.dto.AuthRequests;
import com.timecontour.identity.internal.dto.UserResponseDto;

import java.util.UUID;

public interface UserService {

    UserResponseDto getCurrentUser(UUID id);

    UserResponseDto updateProfile(UUID id, AuthRequests.Profile request);

    void deleteAccount(UUID userId);
}
