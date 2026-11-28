package com.timecontour.service;

import com.timecontour.dto.UserResponseDto;

public interface UserService {

    UserResponseDto getCurrentUser(String keycloakId);

    void registerUser(String keycloakId, String email);

    void updateEmail(String keycloakId, String newEmail);

    void deleteUser(String keycloakId);
}
