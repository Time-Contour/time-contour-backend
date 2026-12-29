package com.timecontour.tasks.internal.controller;

import com.timecontour.tasks.internal.dto.TaskAssignmentRequest;
import com.timecontour.tasks.internal.dto.TaskCommentRequest;
import com.timecontour.tasks.internal.dto.TaskInput;
import com.timecontour.tasks.internal.dto.TaskRelationRequest;
import com.timecontour.tasks.internal.dto.TaskReviewRequest;
import com.timecontour.tasks.internal.dto.TaskStatusRequest;
import com.timecontour.tasks.internal.service.TaskService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/projects/{id}/tasks")
@RequiredArgsConstructor
public class TaskController {
    private final TaskService service;

    /**
     * Создаёт запрошенный ресурс после проверки данных и полномочий.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UUID create(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @Valid @RequestBody TaskInput input) {
        return service.create(user, id, input);
    }

    /**
     * Применяет проверенное обновление с контролем полномочий и версии.
     */
    @PutMapping("/{task}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task,
                       @Valid @RequestBody TaskInput input) {
        service.update(user, id, task, input);
    }

    /**
     * Удаляет ресурс после проверки полномочий и зависимых данных.
     */
    @DeleteMapping("/{task}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task) {
        service.delete(user, id, task);
    }

    /**
     * Назначает участника или исполнителя на указанный ресурс проекта с проверкой полномочий.
     */
    @PutMapping("/{task}/assignee")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void assign(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task,
                       @Valid @RequestBody TaskAssignmentRequest input) {
        service.assign(user, id, task, input);
    }

    /**
     * Идемпотентно сохраняет комментарий задачи и допустимые данные о выполнении работ за смену.
     */
    @PostMapping("/{task}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID comment(@AuthenticationPrincipal UUID user,
                        @PathVariable UUID id,
                        @PathVariable UUID task,
                        @Valid @RequestBody TaskCommentRequest input) {
        return service.comment(user, id, task, input);
    }

    /**
     * Создаёт проверенную связь между двумя задачами.
     */
    @PostMapping("/{task}/relations")
    @ResponseStatus(HttpStatus.CREATED)
    public void link(@AuthenticationPrincipal UUID user,
                     @PathVariable UUID id,
                     @PathVariable UUID task,
                     @Valid @RequestBody TaskRelationRequest input) {
        service.link(user, id, task, input);
    }

    /**
     * Удаляет указанную связь между задачами.
     */
    @DeleteMapping("/{task}/relations/{other}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task,
                       @PathVariable UUID other) {
        service.unlink(user, id, task, other);
    }

    /**
     * Принимает завершённую строительную работу после проверки полномочий приёмки.
     */
    @PostMapping("/{task}/accept")
    @ResponseStatus(HttpStatus.CREATED)
    public void accept(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task) {
        service.accept(user, id, task);
    }

    /**
     * Возвращает работу на доработку с комментарием проверяющего.
     */
    @PostMapping("/{task}/return")
    @ResponseStatus(HttpStatus.CREATED)
    public void revise(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task,
                       @Valid @RequestBody TaskReviewRequest input) {
        service.revise(user, id, task, input);
    }

    /**
     * Отправляет завершённую работу на проверку.
     */
    @PostMapping("/{task}/submit")
    @ResponseStatus(HttpStatus.CREATED)
    public void submit(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task) {
        service.submit(user, id, task);
    }

    /**
     * Проверяет и применяет запрошенный переход статуса.
     */
    @PatchMapping("/{task}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void status(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task,
                       @Valid @RequestBody TaskStatusRequest input) {
        service.status(user, id, task, input);
    }
}
