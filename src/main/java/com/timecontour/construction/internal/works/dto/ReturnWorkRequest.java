package com.timecontour.construction.internal.works.dto;

import jakarta.validation.constraints.Size;

public record ReturnWorkRequest(@Size(max = 1000) String comment) {
}
