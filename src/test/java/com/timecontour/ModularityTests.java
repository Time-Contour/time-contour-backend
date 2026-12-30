package com.timecontour;

import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModularityTests {
    @Test
    void modulesHaveNoCyclesAndOnlyAccessAllowedApis() {
        ApplicationModules modules = ApplicationModules.of(TimecontourApplication.class);
        assertEquals(Set.of("identity", "projects", "tasks", "risks", "shared", "ai", "notifications", "reports"),
            modules.stream().map(module -> module.getIdentifier().toString()).collect(Collectors.toSet()));
        modules.verify();
    }
}
