package com.timecontour.identity.internal.application;

import com.timecontour.identity.api.UserContact;
import com.timecontour.identity.api.UserDirectory;
import com.timecontour.identity.internal.persistence.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
class UserDirectoryImpl implements UserDirectory {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public Optional<UserContact> findContact(UUID userId) {
        return userRepository.findById(userId)
                .map(user -> new UserContact(user.getId(), user.getEmail()));
    }
}
