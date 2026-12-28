package com.timecontour.identity.internal.persistence;

import com.timecontour.identity.internal.application.port.out.UserStore;
import com.timecontour.identity.internal.domain.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, UserStore {

    @Override
    Optional<User> findById(UUID id);

    @Override
    <S extends User> S save(S user);

    @Override
    <S extends User> S saveAndFlush(S user);

    @Override
    void delete(User user);

    @EntityGraph(attributePaths = {"credentials", "roles"})
    Optional<User> findWithCredentialsAndRolesById(UUID id);

    @EntityGraph(attributePaths = {"credentials", "roles"})
    Optional<User> findByEmail(String email);

}
