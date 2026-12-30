package com.timecontour.tasks.internal.service;

import com.timecontour.projects.api.BeforeTransfer;
import com.timecontour.tasks.internal.dto.TaskAssignmentRequest;
import com.timecontour.tasks.internal.dto.TaskCommentRequest;
import com.timecontour.tasks.internal.dto.TaskInput;
import com.timecontour.tasks.internal.dto.TaskRelationRequest;
import com.timecontour.tasks.internal.dto.TaskReviewRequest;
import com.timecontour.tasks.internal.dto.TaskStatusRequest;

import java.time.*;
import java.util.UUID;

import static com.timecontour.shared.Checks.*;

public interface TaskService {
    /**
     * Запрещает изменения состава участников при наличии зависимых назначений на задачи.
     */
    void checkTransfer(BeforeTransfer event);

    /**
     * Создаёт задачу в доступном пользователю отделе проекта после проверки данных и полномочий.
     */
    UUID create(UUID user, UUID id, TaskInput input);

    /**
     * Применяет проверенное обновление с контролем полномочий и версии.
     */
    void update(UUID user, UUID id, UUID task, TaskInput input);

    /**
     * Удаляет ресурс после проверки полномочий и зависимых данных.
     */
    void delete(UUID user, UUID id, UUID task);

    /**
     * Назначает исполнителя задачи из допустимых участников проекта.
     */
    void assign(UUID user, UUID id, UUID task, TaskAssignmentRequest input);

    /**
     * Идемпотентно создаёт текстовый комментарий к задаче и возвращает её в очередь AI-анализа.
     */
    UUID comment(UUID user, UUID id, UUID task, TaskCommentRequest input);

    /**
     * Создаёт проверенную связь между двумя задачами.
     */
    void link(UUID user, UUID id, UUID task, TaskRelationRequest input);

    /**
     * Удаляет указанную связь между задачами.
     */
    void unlink(UUID user, UUID id, UUID task, UUID other);

    /**
     * Проверяет и применяет запрошенный переход статуса.
     */
    void status(UUID user, UUID id, UUID task, TaskStatusRequest input);

    /**
     * Отправляет завершённую работу на проверку.
     */
    void submit(UUID user, UUID id, UUID task);

    /**
     * Принимает завершённую строительную работу после проверки полномочий приёмки.
     */
    void accept(UUID user, UUID id, UUID task);

    /**
     * Возвращает работу на доработку с комментарием проверяющего.
     */
    void revise(UUID user, UUID id, UUID task, TaskReviewRequest input);
}
