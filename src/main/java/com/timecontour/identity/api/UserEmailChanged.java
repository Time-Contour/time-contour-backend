package com.timecontour.identity.api;

import java.util.UUID;

/** Published inside the account transaction. Verification of the previous email must be invalidated. */
public record UserEmailChanged(UUID userId, String previousEmail, String email) {
}
