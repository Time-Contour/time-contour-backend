package com.timecontour.reports.api.dto;

import java.util.UUID;

public record ShiftReportClaim(UUID projectId, UUID token, ShiftReportSnapshot snapshot) {}
