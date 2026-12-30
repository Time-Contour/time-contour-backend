package com.timecontour.tasks.internal.dto;

import jakarta.validation.constraints.*;

import java.time.*;
import java.util.UUID;

public record TaskRelationRequest(@NotNull UUID relatedTaskId) {
}
