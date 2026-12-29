package com.timecontour.identity.api;

import java.util.UUID;

/**
 * Published inside the account transaction so other modules can remove account-owned data.
 */
public record UserDeleted(UUID userId) {
}
