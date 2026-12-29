package com.timecontour.projects.api.dto;

import java.util.UUID;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

public record TeamDepartment(UUID id, String code, String name, String kind) {
    /**
     * Determines whether the department represents construction work.
     */
    public boolean construction() {
        return "CONSTRUCTION".equals(kind);
    }
}
