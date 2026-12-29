package com.timecontour.identity.api;

import java.util.UUID;

/**
 * Local-only provisioning contract used by the demo data initializer.
 */
public interface DemoUserProvisioner {
    /**
     * Creates the demonstration account only when it does not already exist.
     */
    UUID ensureDemoUser(String email, String firstName, String lastName, String password);
}
