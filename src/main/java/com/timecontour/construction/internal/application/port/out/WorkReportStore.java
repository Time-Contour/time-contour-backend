package com.timecontour.construction.internal.application.port.out;

import com.timecontour.construction.internal.domain.WorkReport;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface WorkReportStore {

    List<WorkReport> findByWorkItemIdInOrderByReportDateAsc(Collection<UUID> workItemIds);

    List<WorkReport> findByWorkItemIdOrderByReportDateAsc(UUID workItemId);

    <S extends WorkReport> S save(S report);
}
