package com.timecontour.construction.internal.works.domain;

import com.timecontour.construction.internal.projects.domain.Project;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Getter
@Entity
@Table(name = "work_dependencies", uniqueConstraints = @UniqueConstraint(
        name = "work_dependencies_pair_uq", columnNames = {"predecessor_id", "successor_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WorkDependency {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "predecessor_id", nullable = false)
    private WorkItem predecessor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "successor_id", nullable = false)
    private WorkItem successor;

    @Column(name = "lag_days", nullable = false)
    private Integer lagDays;

    @Column(name = "reserve_days", nullable = false)
    private Integer reserveDays;

    @Builder
    private WorkDependency(Project project, WorkItem predecessor, WorkItem successor,
                           Integer lagDays, Integer reserveDays) {
        this.project = project;
        this.predecessor = predecessor;
        this.successor = successor;
        this.lagDays = lagDays == null ? 0 : lagDays;
        this.reserveDays = reserveDays == null ? 0 : reserveDays;
    }
}
