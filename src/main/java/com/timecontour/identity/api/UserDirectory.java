package com.timecontour.identity.api;

import java.util.Optional;
import java.util.UUID;

/** Account data available to other modules, without credentials or JPA entities. */
public interface UserDirectory {

    Optional<UserContact> findContact(UUID userId);
}
