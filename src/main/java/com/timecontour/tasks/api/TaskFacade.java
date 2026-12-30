package com.timecontour.tasks.api;

import com.timecontour.projects.api.Team;
import com.timecontour.tasks.api.dto.TaskAnalysisSummary;
import com.timecontour.tasks.api.dto.TaskClaim;
import com.timecontour.tasks.api.dto.TaskLink;
import com.timecontour.tasks.api.dto.TaskSnapshot;

import java.time.*;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TaskFacade {

    /**
     * Возвращает идентификаторы задач проекта, ожидающих анализа или готовых к повторному резервированию.
     */
    List<UUID> candidates(UUID projectId);

    /**
     * Резервирует все готовые к анализу задачи проекта на ограниченное время.
     */
    TaskClaim claim(UUID projectId);

    /**
     * Проверяет принадлежность и срок всех резервирований.
     */
    boolean isCurrent(TaskClaim claim, Instant now);

    /**
     * Завершает проверенное резервирование под блокировкой проекта.
     */
    void complete(TaskClaim claim, Instant now);

    /**
     * Освобождает резервирование после ошибки анализа и сохраняет состояние повторной попытки.
     */
    void failed(TaskClaim claim);

    /**
     * Освобождает принадлежащие пакету устаревшие резервирования; истёкшие попытки учитываются как ошибки.
     */
    void discard(TaskClaim claim);

    /**
     * Агрегирует состояния анализа задач проекта, количество просроченных и заблокированных задач.
     */
    TaskAnalysisSummary summary(Team team);

    /**
     * Проверяет существование задачи в пределах указанного проекта.
     */
    boolean exists(UUID projectId, UUID taskId);

    /**
     * Загружает названия задач одним запросом и отмечает ссылки, доступные пользователю.
     */
    List<TaskLink> links(Team team, Collection<UUID> ids);

    /**
     * Собирает снимок всех зарезервированных задач, задач выбранных сменных отчётов и допустимого контекста графа без дубликатов.
     *
     * @param projectId идентификатор проекта
     * @param reservedTaskIds идентификаторы задач, зарезервированных для анализа
     * @param reportTaskIds идентификаторы задач, связанных с выбранными отчётами
     * @return снимки задач с последними комментариями и связями
     */
    List<TaskSnapshot> contextSnapshots(UUID projectId, Collection<UUID> reservedTaskIds, Collection<UUID> reportTaskIds);
}
