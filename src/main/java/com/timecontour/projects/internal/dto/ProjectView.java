package com.timecontour.projects.internal.dto;

import com.timecontour.projects.api.Role;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.*;

public record ProjectView(UUID id, String code, String name, LocalDate planStartDate, LocalDate planEndDate,
                          String timezone, String location, String description, Role role, UUID departmentId,
                          String departmentName, UUID memberId, boolean admin) {
}
