package com.timecontour;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModularityTests {
    @Test
    void modulesHaveNoCyclesAndOnlyAccessAllowedApis() {
        var modules = ApplicationModules.of(TimecontourApplication.class);
        assertEquals(Set.of("identity", "projects", "tasks", "risks", "shared", "ai", "notifications"),
                modules.stream().map(module -> module.getIdentifier().toString()).collect(Collectors.toSet()));
        modules.verify();
    }
}
