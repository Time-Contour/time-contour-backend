package com.timecontour.ai.internal.dto;

import java.time.Instant;

public record GenerationUsage(int limit, int remaining, Instant resetsAt) {
}
