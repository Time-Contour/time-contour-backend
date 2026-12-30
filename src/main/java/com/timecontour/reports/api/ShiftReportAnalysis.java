package com.timecontour.reports.api;

import com.timecontour.reports.api.dto.ShiftReportClaim;
import java.util.List;
import java.util.UUID;

/** Транзакционный контракт резервирования отчётов для модуля рисков. */
public interface ShiftReportAnalysis {
    List<UUID> candidates(UUID projectId);
    ShiftReportClaim claim(UUID projectId, UUID reportId);
    boolean complete(ShiftReportClaim claim, String inputHash);
    void failed(ShiftReportClaim claim);
}
