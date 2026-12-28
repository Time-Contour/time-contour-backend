package com.timecontour.construction.internal.works.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Entity
@Table(name = "work_reports")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WorkReport {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_item_id", nullable = false)
    private WorkItem workItem;

    @Column(name = "author_user_id", nullable = false)
    private UUID authorUserId;

    @Column(name = "report_date", nullable = false)
    private LocalDate reportDate;

    @Column(name = "completed_volume", nullable = false, precision = 14, scale = 3)
    private BigDecimal completedVolume;

    @Column(name = "worker_count", nullable = false)
    private Integer workerCount;

    @Column(name = "downtime_hours", nullable = false, precision = 6, scale = 2)
    private BigDecimal downtimeHours;

    @Column(name = "downtime_reason", length = 300)
    private String downtimeReason;

    @Column(length = 1200)
    private String comment;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Builder
    private WorkReport(WorkItem workItem, UUID authorUserId, LocalDate reportDate,
                       BigDecimal completedVolume, Integer workerCount, BigDecimal downtimeHours,
                       String downtimeReason, String comment) {
        this.workItem = workItem;
        this.authorUserId = authorUserId;
        this.reportDate = reportDate;
        this.completedVolume = completedVolume;
        this.workerCount = workerCount;
        this.downtimeHours = downtimeHours;
        this.downtimeReason = downtimeReason;
        this.comment = comment;
    }
}
