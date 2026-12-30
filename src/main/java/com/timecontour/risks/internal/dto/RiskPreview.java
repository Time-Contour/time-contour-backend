package com.timecontour.risks.internal.dto;

import com.timecontour.risks.internal.entity.AiRisk;

import java.util.UUID;

public record RiskPreview(UUID id, String title, AiRisk.Severity severity, AiRisk.Status status) {
}
