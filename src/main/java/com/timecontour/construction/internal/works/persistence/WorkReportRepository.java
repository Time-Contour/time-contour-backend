package com.timecontour.construction.internal.works.persistence;

import com.timecontour.construction.internal.works.application.port.out.WorkReportStore;
import com.timecontour.construction.internal.works.domain.WorkReport;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface WorkReportRepository extends JpaRepository<WorkReport, UUID>, WorkReportStore {
    @EntityGraph(attributePaths = "workItem")
    List<WorkReport> findByWorkItemIdInOrderByReportDateAsc(Collection<UUID> workItemIds);

    @EntityGraph(attributePaths = "workItem")
    List<WorkReport> findByWorkItemIdOrderByReportDateAsc(UUID workItemId);
}
