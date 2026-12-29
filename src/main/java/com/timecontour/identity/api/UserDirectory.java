package com.timecontour.identity.api;

import java.util.*;

public interface UserDirectory {
    boolean admin(UUID id);
    boolean exists(UUID id);
    List<Person> people(Collection<UUID> ids);
    List<Person> search(String query, int page);
}
