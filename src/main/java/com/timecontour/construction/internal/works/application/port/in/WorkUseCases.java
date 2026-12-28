package com.timecontour.construction.internal.works.application.port.in;

import com.timecontour.construction.internal.works.dto.ReportView;
import com.timecontour.construction.internal.works.dto.WorkCreateRequest;
import com.timecontour.construction.internal.works.dto.WorkDetailView;
import com.timecontour.construction.internal.works.dto.WorkReportRequest;
import com.timecontour.construction.internal.works.dto.WorkView;

import java.util.List;
import java.util.UUID;

public interface WorkUseCases {

    List<WorkView> listWorks(UUID projectId);

    WorkDetailView getWork(UUID projectId, UUID workId);

    WorkView createWork(UUID projectId, UUID actorId, WorkCreateRequest request);

    ReportView addReport(UUID projectId, UUID workId, UUID actorId, WorkReportRequest request);

    void submitForReview(UUID projectId, UUID workId, UUID actorId);

    void acceptWork(UUID projectId, UUID workId, UUID actorId);

    void returnWork(UUID projectId, UUID workId, UUID actorId, String comment);
}
