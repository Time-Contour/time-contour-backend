package com.timecontour.risks.internal.service;

import com.timecontour.risks.internal.dto.RiskFeed;
import com.timecontour.risks.internal.dto.RiskOverview;
import com.timecontour.risks.internal.dto.RiskPreview;
import com.timecontour.risks.internal.dto.RiskStatusRequest;
import com.timecontour.risks.internal.entity.AiRisk.*;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.*;

import static com.timecontour.shared.Checks.*;

public interface RiskService {
    /**
     * Возвращает страницу актуальных рисков доступного пользователю проекта с фильтрами статуса, критичности и категории.
     */
    RiskFeed list(UUID user, UUID id, Status status, Severity severity, String category, Integer page);

    /** Возвращает сводку рисков для обзора проекта. */
    RiskOverview summary(UUID userId, UUID projectId);

    /**
     * Возвращает историю рисков выбранной задачи.
     */
    RiskFeed history(UUID user, UUID id, UUID task, Status status, Severity severity, Boolean current, Integer page);

    /**
     * Возвращает краткую информацию о последнем актуальном риске задачи.
     */
    List<RiskPreview> preview(UUID user, UUID project, UUID task);

    /**
     * Изменяет статус актуального риска после проверки права управления рисками проекта.
     */
    void change(UUID user, UUID id, UUID risk, RiskStatusRequest input);
}
