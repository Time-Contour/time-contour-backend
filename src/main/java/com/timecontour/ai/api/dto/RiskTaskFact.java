package com.timecontour.ai.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

public record RiskTaskFact(UUID id, String code, String title, String description, String department, String kind,
                           String status, LocalDate start, LocalDate end, LocalDate expected, LocalDate forecast,
                           BigDecimal progress, String blocked, String review, List<UUID> related,
                           RiskVolume volume, List<String> comments) {
}
