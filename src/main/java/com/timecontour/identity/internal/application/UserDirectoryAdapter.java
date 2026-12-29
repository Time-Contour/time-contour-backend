package com.timecontour.identity.internal.application;

import com.timecontour.identity.api.*;
import com.timecontour.identity.internal.persistence.UserRepository;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UserDirectoryAdapter implements UserDirectory {
    private final UserRepository users;
    public boolean admin(UUID id) { return users.isAdmin(id); }
    public boolean exists(UUID id) { return users.existsById(id); }
    public List<Person> people(Collection<UUID> ids) { return users.people(ids); }
    public List<Person> search(String query, int page) {
        return users.search(query.strip().toLowerCase(Locale.ROOT), PageRequest.of(page, 15));
    }
}
