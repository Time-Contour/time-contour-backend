package com.timecontour.service;

import com.timecontour.dto.AuthRequests;
import com.timecontour.dto.UserResponseDto;

import java.util.UUID;

public interface UserService {

    UserResponseDto getCurrentUser(UUID id);

    UserResponseDto updateProfile(UUID id, AuthRequests.Profile request);

    void deleteAccount(UUID userId);
}
