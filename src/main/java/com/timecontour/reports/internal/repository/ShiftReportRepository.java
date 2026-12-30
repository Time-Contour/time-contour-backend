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
    Optional<ShiftReport> findByProjectIdAndId(UUID projectId, UUID reportId);

    boolean existsByAuthorMemberIdAndReportDate(UUID authorMemberId, LocalDate reportDate);

    boolean existsByAuthorMemberId(UUID authorMemberId);

    Page<ShiftReport> findByProjectIdAndAuthorMemberIdIn(UUID projectId, Collection<UUID> authors, Pageable pageable);

    /** Выбирает только ожидающие анализа отчёты, исключая исчерпанные версии. */
    @Query("""
        select report from ShiftReport report where report.projectId = :projectId
        and (report.aiStatus = 'PENDING'
            or (report.aiStatus = 'RETRY' and report.aiNextAttemptAt <= :now)
            or (report.aiStatus = 'PROCESSING' and report.aiLeaseUntil <= :now))
        order by report.updatedAt, report.id
        """)
    List<ShiftReport> candidates(UUID projectId, Instant now);

    /** Загружает выбранные отчёты проекта без отдельных запросов на каждый отчёт. */
    List<ShiftReport> findAllByProjectIdAndIdIn(UUID projectId, Collection<UUID> reportIds);
}
