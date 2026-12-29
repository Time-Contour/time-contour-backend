package com.timecontour;

import org.springframework.core.env.Environment;

final class ProfileGuard {
    public static void validate(Environment environment) {
        var profiles = environment.getActiveProfiles();
        if (profiles.length != 1 || !java.util.Set.of("local","prod").contains(profiles[0])) {
            throw new IllegalStateException("Укажите один профиль SPRING_PROFILES_ACTIVE=local или prod");
        }
        if ("prod".equals(profiles[0]) && environment.getRequiredProperty("app.ai.deepseek.api-key").isBlank()) {
            throw new IllegalStateException("Для prod нужен DEEPSEEK_API_KEY");
        }
    }

}
