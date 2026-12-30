package com.timecontour.ai.api.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record RiskTaskFact(UUID id, String code, String title, String description, String department,
                           String status, LocalDate start, LocalDate end, String location, boolean overdue,
                           List<UUID> related, List<String> comments) {
}
