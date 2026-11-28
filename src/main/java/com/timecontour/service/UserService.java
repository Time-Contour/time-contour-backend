package com.timecontour.service;

import com.timecontour.dto.UserResponseDto;

public interface UserService {

    UserResponseDto getCurrentUser(String keycloakId);

    void registerUser(String keycloakId, String email, String firstName, String lastName);

    void updateEmail(String keycloakId, String newEmail);

    void updateProfile(String keycloakId, String firstName, String lastName);

    void deleteUser(String keycloakId);
}
