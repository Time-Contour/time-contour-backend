package com.timecontour.service.impl;

import com.timecontour.dto.AuthRequests;
import com.timecontour.dto.UserResponseDto;
import com.timecontour.mapper.UserMapper;
import com.timecontour.repository.UserRepository;
import com.timecontour.service.UserService;
import com.timecontour.service.exception.AccountException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.timecontour.service.exception.AccountException.Reason.UNAUTHENTICATED;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Override
    @Transactional(readOnly = true)
    public UserResponseDto getCurrentUser(UUID id) {
        return userMapper.toDto(userRepository.findById(id)
                .orElseThrow(() -> new AccountException(UNAUTHENTICATED, "Требуется авторизация.")));
    }

    @Override
    @Transactional
    public UserResponseDto updateProfile(UUID id, AuthRequests.Profile request) {
        var user = userRepository.findById(id)
                .orElseThrow(() -> new AccountException(UNAUTHENTICATED, "Требуется авторизация."));
        user.setFirstName(request.firstName().strip());
        user.setLastName(request.lastName().strip());
        userRepository.save(user);
        return userMapper.toDto(user);
    }

    @Override
    @Transactional
    public void deleteAccount(UUID userId) {
        userRepository.deleteById(userId);
    }
}
