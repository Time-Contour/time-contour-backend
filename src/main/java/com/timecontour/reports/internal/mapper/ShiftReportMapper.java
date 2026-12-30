package com.timecontour.reports.internal.mapper;

import com.timecontour.reports.internal.dto.ShiftReportView;
import com.timecontour.reports.api.dto.ShiftReportSnapshot;
import com.timecontour.reports.internal.entity.ShiftReport;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapping;
import com.timecontour.shared.MapStructConfig;
import org.mapstruct.Mapper;

@Mapper(config = MapStructConfig.class)
public interface ShiftReportMapper {
    /**
     * Формирует DTO отчёта с именем автора и вычисленным правом редактирования.
     */
    @Mapping(target = "authorName", source = "authorName")
    @Mapping(target = "editable", source = "editable")
    ShiftReportView toView(ShiftReport report, String authorName, boolean editable);

    /**
     * Формирует снимок отчёта с идентификаторами связанных задач.
     */
    @Mapping(target = "taskIds", source = "taskIds")
    ShiftReportSnapshot toSnapshot(ShiftReport report, List<UUID> taskIds);
}
