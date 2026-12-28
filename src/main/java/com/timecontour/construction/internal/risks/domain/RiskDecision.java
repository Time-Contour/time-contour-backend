package com.timecontour.construction.internal.risks.domain;

import com.timecontour.construction.internal.projects.domain.Project;
import com.timecontour.construction.internal.works.domain.WorkItem;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Entity
@Table(name = "risk_decisions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RiskDecision {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_item_id", nullable = false)
    private WorkItem workItem;

    @Column(name = "author_user_id", nullable = false)
    private UUID authorUserId;

    @Column(nullable = false, length = 500)
    private String decision;

    @Column(nullable = false, length = 1000)
    private String action;

    @Column(name = "responsible_user_id")
    private UUID responsibleUserId;

    @Column(name = "follow_up_date")
    private LocalDate followUpDate;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Builder
    private RiskDecision(Project project, WorkItem workItem, UUID authorUserId, String decision,
                         String action, UUID responsibleUserId, LocalDate followUpDate) {
        this.project = project;
        this.workItem = workItem;
        this.authorUserId = authorUserId;
        this.decision = decision;
        this.action = action;
        this.responsibleUserId = responsibleUserId;
        this.followUpDate = followUpDate;
    }
}
