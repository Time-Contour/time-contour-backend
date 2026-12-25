package com.timecontour.identity.api;

import java.util.UUID;

/** Published inside the account transaction. External side effects require an AFTER_COMMIT listener. */
public record UserRegistered(UUID userId, String email) {
}
