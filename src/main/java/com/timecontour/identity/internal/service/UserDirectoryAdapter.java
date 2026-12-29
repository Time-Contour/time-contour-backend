package com.timecontour.identity.internal.service;

import com.timecontour.identity.api.Person;
import com.timecontour.identity.api.UserDirectory;
import com.timecontour.identity.internal.repository.UserRepository;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UserDirectoryAdapter implements UserDirectory {
    private final UserRepository userRepository;

    /**
     * Checks whether the account has the global administrator role.
     */
    public boolean admin(UUID id) {
        return userRepository.isAdmin(id);
    }

    /**
     * Checks that the requested resource exists in its scope.
     */
    public boolean exists(UUID id) {
        return userRepository.existsById(id);
    }

    /**
     * Loads directory names for a collection of user identifiers.
     */
    public List<Person> people(Collection<UUID> ids) {
        return userRepository.people(ids);
    }

    /**
     * Returns a bounded page of directory matches.
     */
    public List<Person> search(String query, int page) {
        return userRepository.search(query.strip().toLowerCase(Locale.ROOT), PageRequest.of(page, 15));
    }
}
