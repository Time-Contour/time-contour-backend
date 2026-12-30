package com.timecontour.projects.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ProjectAccess {
    /**
     * Загружает контекст проекта после проверки права на чтение.
     */
    Team read(UUID project, UUID user);

    /**
     * Загружает проект с блокировкой в базе данных после проверки доступа.
     */
    Team write(UUID project, UUID user);

    /**
     * Устанавливает блокировку проекта в базе данных в текущей транзакции.
     */
    void lock(UUID id);

    /**
     * Возвращает настроенный часовой пояс проекта.
     */
    String timezone(UUID project);

    /**
     * Загружает согласованный снимок данных проекта или группы задач.
     */
    Team snapshot(UUID project);

    /**
     * Проверяет участие пользователя в выбранном проекте.
     */
    boolean participant(UUID project, UUID user);

    /**
     * Возвращает идентификаторы проектов, доступных для фоновой обработки.
     */
    List<UUID> projectIds();

    /**
     * Атомарно резервирует генерацию или отклоняет запрос при исчерпании суточного лимита.
     */
    boolean reserve(UUID project, Instant now);
}
