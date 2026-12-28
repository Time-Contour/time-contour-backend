package com.timecontour.identity.api;

import java.util.UUID;

public interface UserDirectory {
    boolean exists(UUID userId);
}