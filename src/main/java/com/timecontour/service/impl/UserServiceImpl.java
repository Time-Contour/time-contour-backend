package com.timecontour.service.impl;


import com.timecontour.dto.UserResponseDto;
import com.timecontour.entity.User;
import com.timecontour.mapper.UserMapper;
import com.timecontour.service.UserService;
import com.timecontour.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserResponseDto getCurrentUser(String keycloakId) {
        User user = userRepository.findByKeycloakId(keycloakId)
            .orElseThrow(() -> new EntityNotFoundException("User not found: keycloakId=" + keycloakId));

        return userMapper.toDto(user);
    }

    @Override
    @Transactional
    public void registerUser(String keycloakId, String email, String firstName, String lastName) {
        if (userRepository.existsByKeycloakId(keycloakId)) {
            log.debug("User already exists: keycloakId={}", keycloakId);
            return;
        }

        User user = new User(keycloakId, email, firstName, lastName);

        userRepository.save(user);

        log.debug("User registered: keycloakId={}", keycloakId);
    }

    @Override
    @Transactional
    public void updateEmail(String keycloakId, String newEmail) {
        User user = userRepository.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: keycloakId=" + keycloakId));

        user.setEmail(newEmail);
        userRepository.save(user);

        log.debug("User email updated: keycloakId={}", keycloakId);
    }

    @Override
    @Transactional
    public void updateProfile(String keycloakId, String firstName, String lastName) {
        User user = userRepository.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found: " + keycloakId
                ));

        if (firstName != null) {
            user.setFirstName(firstName);
        }

        if (lastName != null) {
            user.setLastName(lastName);
        }
        userRepository.save(user);

        log.debug("User profile updated: keycloakId={}", keycloakId);
    }

    @Override
    @Transactional
    public void deleteUser(String keycloakId) {
        userRepository.deleteByKeycloakId(keycloakId);
    }
}
