package com.timecontour.risks.internal.dto;

import com.timecontour.risks.internal.entity.AiRisk;
import jakarta.validation.constraints.NotNull;

import java.util.*;

public record RiskStatusRequest(@NotNull AiRisk.Status status) {
}
