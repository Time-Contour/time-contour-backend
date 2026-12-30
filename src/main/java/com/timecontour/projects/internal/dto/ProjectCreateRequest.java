package com.timecontour.projects.internal.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.*;

public record ProjectCreateRequest(@NotBlank @Size(max = 40) String code, @NotBlank @Size(max = 200) String name,
                                   @NotNull LocalDate planStartDate, @NotNull LocalDate planEndDate,
                                   @NotBlank @Size(max = 80) String timezone, UUID managerId,
                                   @Size(max = 255) String location, @Size(max = 1000) String description) {
}
