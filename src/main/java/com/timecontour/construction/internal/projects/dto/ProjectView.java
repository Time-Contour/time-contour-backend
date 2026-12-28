package com.timecontour.construction.internal.projects.dto;

import com.timecontour.construction.internal.projects.domain.ProjectRole;

import java.time.LocalDate;
import java.util.UUID;

public record ProjectView(
        UUID id,
        String code,
        String name,
        String location,
        LocalDate planStartDate,
        LocalDate planEndDate,
        ProjectRole role,
        UUID departmentId
) {
}
