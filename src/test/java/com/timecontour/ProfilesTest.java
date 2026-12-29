package com.timecontour;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class ProfilesTest {
    @Test
    void exactlyOneSupportedProfileAndProdKey() {
        var env=new MockEnvironment();
        assertThrows(IllegalStateException.class,()->ProfileGuard.validate(env));
        env.setActiveProfiles("test");
        assertThrows(IllegalStateException.class,()->ProfileGuard.validate(env));
        env.setActiveProfiles("prod","local");
        assertThrows(IllegalStateException.class,()->ProfileGuard.validate(env));
        env.setActiveProfiles("local");
        ProfileGuard.validate(env);
        env.setActiveProfiles("prod");
        assertThrows(IllegalStateException.class,()->ProfileGuard.validate(env));
        env.setProperty("app.ai.deepseek.api-key","fake-test-key");
        ProfileGuard.validate(env);
    }
}
