package com.timecontour.identity.internal.application.port.out;

import com.timecontour.identity.internal.domain.User;

import java.util.Optional;
import java.util.UUID;

public interface UserStore {

    Optional<User> findById(UUID userId);

    Optional<User> findByEmail(String email);

    Optional<User> findWithCredentialsAndRolesById(UUID userId);

    User save(User user);

    User saveAndFlush(User user);

    void delete(User user);
}
