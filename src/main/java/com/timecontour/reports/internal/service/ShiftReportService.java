package com.timecontour.reports.internal.service;

import com.timecontour.reports.internal.dto.*;
import com.timecontour.shared.PageResult;
import java.util.UUID;

public interface ShiftReportService {
    PageResult<ShiftReportView> list(UUID userId, UUID projectId, Integer page);
    ShiftReportDetail detail(UUID userId, UUID projectId, UUID reportId);
    UUID create(UUID userId, UUID projectId, ShiftReportRequest request);
    void update(UUID userId, UUID projectId, UUID reportId, ShiftReportRequest request);
}
