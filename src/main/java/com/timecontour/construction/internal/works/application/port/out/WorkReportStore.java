package com.timecontour.construction.internal.works.application.port.out;

import com.timecontour.construction.internal.works.domain.WorkReport;

import java.util.List;
import java.util.UUID;

public interface WorkReportStore {

    List<WorkReport> findByWorkItemIdInOrderByReportDateAsc(List<UUID> workItemIds);

    List<WorkReport> findByWorkItemIdOrderByReportDateAsc(UUID workItemId);

    <S extends WorkReport> S save(S report);
}
