package com.timecontour.reports.api;

import com.timecontour.reports.api.dto.ShiftReportClaim;
import com.timecontour.reports.api.dto.ShiftReportSnapshot;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Транзакционный контракт резервирования отчётов для модуля рисков.
 */
public interface ShiftReportAnalysis {
    /**
     * Резервирует все готовые отчёты проекта.
     */
    ShiftReportClaim claim(UUID projectId);

    /**
     * Загружает актуальные снимки именно тех отчётов, которые вошли в пакет.
     */
    List<ShiftReportSnapshot> currentSnapshots(ShiftReportClaim claim);

    /**
     * Проверяет, что резервирования отчётов принадлежат этому запуску.
     */
    boolean isCurrent(ShiftReportClaim claim, Instant now);

    /**
     * Завершает проверенные резервирования под блокировкой проекта.
     */
    void complete(ShiftReportClaim claim, String inputHash, Instant now);

    /**
     * Возвращает отчёты с устаревшим контекстом в очередь без лишней попытки.
     */
    void discard(ShiftReportClaim claim);

    /**
     * Фиксирует ошибку только для резервирований данного запуска.
     */
    void failed(ShiftReportClaim claim);
}
