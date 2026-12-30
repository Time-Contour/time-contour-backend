package com.timecontour.reports.internal.service;

import com.timecontour.reports.internal.dto.*;
import com.timecontour.shared.PageResult;

import java.util.UUID;

public interface ShiftReportService {
    /**
     * Возвращает страницу сменных отчётов, доступных участнику проекта.
     *
     * @param userId идентификатор пользователя
     * @param projectId идентификатор проекта
     * @param page номер страницы, начиная с нуля
     * @return страница доступных отчётов
     */
    PageResult<ShiftReportView> list(UUID userId, UUID projectId, Integer page);

    /**
     * Загружает доступный пользователю отчёт и ссылки на его задачи.
     */
    ShiftReportDetail detail(UUID userId, UUID projectId, UUID reportId);

    /**
     * Создаёт сменный отчёт текущего участника, проверяя уникальность даты и доступность выбранных задач.
     */
    UUID create(UUID userId, UUID projectId, ShiftReportRequest request);

    /**
     * Сохраняет изменения отчёта его автором с проверкой версии и неизменности даты смены.
     */
    void update(UUID userId, UUID projectId, UUID reportId, ShiftReportRequest request);
}
