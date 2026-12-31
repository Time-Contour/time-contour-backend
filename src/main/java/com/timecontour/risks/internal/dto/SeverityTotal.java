package com.timecontour.risks.internal.dto;

import com.timecontour.risks.internal.entity.AiRisk.Severity;

/** Число актуальных рисков одного уровня критичности. */
public record SeverityTotal(Severity severity, long amount) {
}
