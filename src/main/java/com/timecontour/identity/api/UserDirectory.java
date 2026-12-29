package com.timecontour.identity.api;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface UserDirectory {
    /**
     * Checks whether the account has the global administrator role.
     */
    boolean admin(UUID id);

    /**
     * Checks that the requested resource exists in its scope.
     */
    boolean exists(UUID id);

    /**
     * Loads directory names for a collection of user identifiers.
     */
    List<Person> people(Collection<UUID> ids);

    /**
     * Returns a bounded page of directory matches.
     */
    List<Person> search(String query, int page);
}
