package com.timecontour.tasks.internal.dto;

import jakarta.validation.constraints.*;

import java.time.*;
import java.util.*;

public record TaskReviewRequest(@NotBlank @Size(max = 1000) String comment) {
}
