package com.timecontour.reports.internal.repository;

import com.timecontour.reports.internal.entity.ShiftReport;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ShiftReportRepository extends JpaRepository<ShiftReport, UUID> {
    /**
     * Находит отчёт по идентификатору только в пределах указанного проекта.
     */
    Optional<ShiftReport> findByProjectIdAndId(UUID projectId, UUID reportId);

    /**
     * Проверяет наличие отчёта участника за указанную календарную дату.
     */
    boolean existsByAuthorMemberIdAndReportDate(UUID authorMemberId, LocalDate reportDate);

    /**
     * Проверяет, есть ли у участника сохранённые сменные отчёты.
     */
    boolean existsByAuthorMemberId(UUID authorMemberId);

    /**
     * Возвращает страницу отчётов проекта, авторы которых входят в разрешённый набор участников.
     */
    Page<ShiftReport> findByProjectIdAndAuthorMemberIdIn(UUID projectId, Collection<UUID> authors, Pageable pageable);

    /**
     * Выбирает ожидающие анализа отчёты, отчёты с наступившим сроком RETRY и истёкшим резервированием PROCESSING.
     */
    @Query("""
        select report from ShiftReport report where report.projectId = :projectId
        and (report.aiStatus = com.timecontour.shared.AiAnalysisStatus.PENDING
            or (report.aiStatus = com.timecontour.shared.AiAnalysisStatus.RETRY and report.aiNextAttemptAt <= :now)
            or (report.aiStatus = com.timecontour.shared.AiAnalysisStatus.PROCESSING and report.aiLeaseUntil <= :now))
        order by report.updatedAt, report.id
        """)
    List<ShiftReport> candidates(UUID projectId, Instant now);

    /**
     * Загружает выбранные отчёты проекта без отдельных запросов на каждый отчёт.
     */
    List<ShiftReport> findAllByProjectIdAndIdIn(UUID projectId, Collection<UUID> reportIds);
}
