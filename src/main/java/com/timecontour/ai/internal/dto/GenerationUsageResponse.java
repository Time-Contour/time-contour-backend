package com.timecontour.ai.internal.dto;

import java.time.Instant;

public record GenerationUsageResponse(int limit, int remaining, Instant resetsAt, boolean riskUsesModel,
                                      int contextMaxCharacters, int maxMessageCharacters, int maxMessages) {
}
