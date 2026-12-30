package com.timecontour.projects.api.dto;

import com.timecontour.projects.api.DepartmentKind;

import java.util.UUID;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

public record TeamDepartment(UUID id, String code, String name, DepartmentKind kind) {
    /**
     * Проверяет, относится ли отдел к строительному производству.
     */
    public boolean construction() {
        return kind == DepartmentKind.CONSTRUCTION;
    }
}
