package com.timecontour.construction.internal.dto;

import jakarta.validation.constraints.Size;

public record ReturnWorkRequest(@Size(max = 1000) String comment) {
}
