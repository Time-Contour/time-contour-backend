package com.timecontour.identity.api;

import java.util.UUID;

/** An immutable snapshot; callers must recheck the email before confirming a verification code. */
public record UserContact(UUID userId, String email) {
}
