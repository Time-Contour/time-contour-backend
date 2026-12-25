package com.timecontour.emailverification.api;

import java.util.UUID;

/** Future module entry point. No implementation or HTTP endpoint is registered yet. */
public interface EmailVerification {

    void requestCode(UUID userId);

    void confirm(UUID userId, String code);
}
