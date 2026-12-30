package com.timecontour.tasks.internal.service;

import com.timecontour.projects.api.DemoCreated;
import com.timecontour.tasks.internal.dto.TaskInput;
import com.timecontour.tasks.internal.dto.TaskRelationRequest;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
@RequiredArgsConstructor
class DemoTasks {
    private final TaskService taskService;

    /**
     * Создаёт демонстрационный граф с заблокированной поставкой и задачами рабочих.
     */
    @EventListener
    void created(DemoCreated demo) {
        LocalDate today = demo.today();
        UUID deliveryId = taskService.create(demo.user(), demo.project(), new TaskInput(demo.supply(), demo.head(),
            "S-001", "Закупить плитку", "Поставщик перенёс отгрузку", null, today.plusDays(2), "BLOCKED", null, null, null));
        UUID floorId = taskService.create(demo.foremanUserId(), demo.project(), new TaskInput(demo.site(), demo.worker(),
            "W-002", "Укладка плитки в коридоре", "Подготовить основание и уложить плитку", today.plusDays(3),
            today.plusDays(8), "OPEN", "1 этаж", null, Set.of()));
        taskService.link(demo.user(), demo.project(), floorId,
            new TaskRelationRequest(deliveryId));
        taskService.create(demo.foremanUserId(), demo.project(), new TaskInput(demo.site(), demo.lead(),
            "W-003", "Затирка швов", null, today.plusDays(9), today.plusDays(10), "OPEN", null, null, Set.of(floorId)));
    }
}
