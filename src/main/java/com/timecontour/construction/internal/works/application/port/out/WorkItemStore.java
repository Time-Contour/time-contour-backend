package com.timecontour.construction.internal.works.application.port.out;

import com.timecontour.construction.internal.works.domain.WorkItem;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkItemStore {

    List<WorkItem> findByProjectIdOrderByPlanStartDateAsc(UUID projectId);

    Optional<WorkItem> findByIdAndProjectId(UUID workId, UUID projectId);

    Optional<WorkItem> findByProjectIdAndCode(UUID projectId, String code);

    List<WorkItem> findAllById(Iterable<UUID> workIds);

    <S extends WorkItem> S save(S workItem);

    <S extends WorkItem> S saveAndFlush(S workItem);

    int clearResponsibleAssignments(UUID userId);

    int clearBrigadierAssignments(UUID userId);
}
