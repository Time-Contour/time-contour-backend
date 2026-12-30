package com.timecontour.projects.internal.dto;

import jakarta.validation.constraints.*;

import java.util.*;

public record DepartmentRequest(@NotBlank @Size(max = 40) String code, @NotBlank @Size(max = 160) String name,
                                @NotNull @Pattern(regexp = "CONSTRUCTION|OTHER") String kind) {
}
