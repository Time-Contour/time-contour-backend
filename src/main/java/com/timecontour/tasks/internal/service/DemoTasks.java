package com.timecontour.tasks.internal.service;

import com.timecontour.projects.api.DemoCreated;
import com.timecontour.tasks.internal.dto.TaskInput;
import java.math.BigDecimal;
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
     * Инициализирует демонстрационные задачи после создания проекта.
     */
    @EventListener
    void created(DemoCreated demo) {
        UUID user = demo.user();
        UUID project = demo.project();
        UUID site = demo.site();
        UUID supply = demo.supply();
        UUID lead = demo.lead();
        UUID worker = demo.worker();
        UUID head = demo.head();
        LocalDate today = demo.today();
        UUID delivery = taskService.create(user, project, new TaskInput(supply, head, "S-001", "Закупить плитку", null, null,
            today.plusDays(2), today.plusDays(7), "Поставщик перенёс отгрузку", "BLOCKED", null, null, null, null, null));
        UUID floor = taskService.create(user, project, new TaskInput(site, worker, "W-002", "Укладка плитки в коридоре",
            "Подготовить основание и уложить плитку", today.plusDays(3), today.plusDays(8), null, null, null,
            BigDecimal.valueOf(200), "м²", "1 этаж", null, Set.of(delivery)));
        taskService.create(user, project, new TaskInput(site, lead, "W-003", "Затирка швов", null, today.plusDays(9),
            today.plusDays(10), null, null, null, BigDecimal.valueOf(200), "м²", null, null, Set.of(floor)));
    }
}
