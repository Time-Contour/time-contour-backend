package com.timecontour.reports.internal.dto;

import com.timecontour.tasks.api.dto.TaskLink;

import java.util.List;

public record ShiftReportDetail(ShiftReportView report, List<TaskLink> tasks) {
}
