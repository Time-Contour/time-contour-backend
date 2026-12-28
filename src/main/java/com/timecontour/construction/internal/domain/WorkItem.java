package com.timecontour.construction.internal.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "work_items", uniqueConstraints = @UniqueConstraint(
        name = "work_items_project_code_uq", columnNames = {"project_id", "code"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WorkItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 220)
    private String title;

    @Column(length = 1500)
    private String description;

    @Column(length = 180)
    private String location;

    @Column(nullable = false, length = 24)
    private String unit;

    @Column(name = "planned_volume", nullable = false, precision = 14, scale = 3)
    private BigDecimal plannedVolume;

    @Column(name = "completed_volume", nullable = false, precision = 14, scale = 3)
    private BigDecimal completedVolume;

    @Column(name = "plan_start_date", nullable = false)
    private LocalDate planStartDate;

    @Column(name = "plan_end_date", nullable = false)
    private LocalDate planEndDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private WorkStatus status;

    @Column(name = "responsible_user_id")
    private UUID responsibleUserId;

    @Column(name = "brigadier_user_id")
    private UUID brigadierUserId;

    @Column(name = "crew_name", length = 120)
    private String crewName;

    @Column(name = "review_comment", length = 1000)
    private String reviewComment;

    @Version
    private long version;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    @Builder
    private WorkItem(Project project, String code, String title, String description, String location,
                     String unit, BigDecimal plannedVolume, BigDecimal completedVolume,
                     LocalDate planStartDate, LocalDate planEndDate, WorkStatus status,
                     UUID responsibleUserId, UUID brigadierUserId, String crewName) {
        this.project = project;
        this.code = code;
        this.title = title;
        this.description = description;
        this.location = location;
        this.unit = unit;
        this.plannedVolume = plannedVolume;
        this.completedVolume = completedVolume == null ? BigDecimal.ZERO : completedVolume;
        this.planStartDate = planStartDate;
        this.planEndDate = planEndDate;
        this.status = status == null ? WorkStatus.PLANNED : status;
        this.responsibleUserId = responsibleUserId;
        this.brigadierUserId = brigadierUserId;
        this.crewName = crewName;
    }
}
