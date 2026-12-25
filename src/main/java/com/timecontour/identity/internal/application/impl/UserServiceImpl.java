package com.timecontour.identity.internal.application.impl;

import com.timecontour.identity.api.UserDeleted;
import com.timecontour.identity.internal.dto.AuthRequests;
import com.timecontour.identity.internal.dto.UserResponseDto;
import com.timecontour.identity.internal.mapper.UserMapper;
import com.timecontour.identity.internal.persistence.UserRepository;
import com.timecontour.identity.internal.application.UserService;
import com.timecontour.identity.internal.application.exception.AccountException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.timecontour.identity.internal.application.exception.AccountException.Reason.UNAUTHENTICATED;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final ApplicationEventPublisher events;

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
        userRepository.findById(userId).ifPresent(user -> {
            userRepository.delete(user);
            events.publishEvent(new UserDeleted(userId));
        });
    }
}
