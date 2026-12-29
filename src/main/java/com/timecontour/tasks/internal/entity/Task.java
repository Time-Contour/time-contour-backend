package com.timecontour.tasks.internal.entity;

import com.timecontour.tasks.internal.dto.TaskInput;
import jakarta.persistence.*;
import java.math.*;
import java.time.*;
import java.util.*;
import lombok.Getter;
import org.hibernate.annotations.OptimisticLock;

import static com.timecontour.shared.Checks.*;

@Getter
@Entity
@Table(name = "tasks", uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "code"}))
public class Task {
    private static final BigDecimal FULL_PROGRESS = BigDecimal.valueOf(100);
    private static final int PERCENT_DECIMAL_SHIFT = 2;
    private static final int PROGRESS_SCALE = 2;
    @Id
    @GeneratedValue
    private UUID id;
    private UUID projectId;
    private UUID departmentId;
    private UUID assigneeMemberId;
    private String code;
    private String title;
    private String description;
    private String status;
    private LocalDate plannedStart, plannedEnd, expectedCompletionDate, actualStart, actualEnd;
    @Column(precision = 5, scale = 2)
    private BigDecimal progress = BigDecimal.ZERO;
    private String blockedReason;
    @Version
    private long version;
    private Instant createdAt, updatedAt;
    @Column(precision = 14, scale = 3)
    private BigDecimal plannedVolume;
    @Column(precision = 14, scale = 3)
    private BigDecimal completedVolume;
    private String unit, location, reviewComment;
    @OptimisticLock(excluded = true)
    private String aiStatus = "PENDING";
    @OptimisticLock(excluded = true)
    private String aiInputHash;
    @OptimisticLock(excluded = true)
    private Instant aiAnalyzedAt, aiNextAttemptAt, aiLeaseUntil;
    @OptimisticLock(excluded = true)
    private UUID aiClaimToken;
    @OptimisticLock(excluded = true)
    private int aiAttempts;
    @OptimisticLock(excluded = true)
    private String aiLastError;

    protected Task() {
    }

    public Task(UUID project, Instant now) {
        projectId = project;
        createdAt = now;
    }

    /**
     * Проверяет и обновляет плановые параметры задачи.
     */
    public void plan(TaskInput input, boolean construction, Instant now, ZoneId zone) {
        require(input.plannedStart() == null || !input.plannedStart().isAfter(input.plannedEnd()), "Проверьте даты.");
        if (construction) {
            require(input.plannedVolume() != null && input.unit() != null && !input.unit().isBlank()
                && input.plannedStart() != null, "Нужны объём, единица и дата начала.");
            if (completedVolume == null) {
                completedVolume = BigDecimal.ZERO;
            }
            require(input.plannedVolume().compareTo(completedVolume) >= 0, "План меньше выполненного объёма.");
            require(completedVolume.signum() == 0 || input.unit().strip().equals(unit), "Нельзя менять единицу после начала.");
            plannedVolume = input.plannedVolume();
            if (completedVolume.compareTo(plannedVolume) < 0) {
                actualEnd = null;
            }
            unit = input.unit().strip();
            location = input.location();
            calculate();
            if (status == null) {
                status = "PLANNED";
            }
            require(input.status() == null || status.equals(input.status()), "Используйте приёмку.");
        } else {
            require(input.plannedVolume() == null && input.unit() == null && input.location() == null, "Лишние строительные поля.");
            if (status == null) {
                status = "OPEN";
            }
            if (input.status() != null) {
                ordinaryStatus(input.status(), input.blockedReason(), input.expectedCompletionDate(), now, zone);
            }
        }
        departmentId = input.departmentId();
        code = input.code().strip();
        title = input.title().strip();
        description = input.description();
        plannedStart = input.plannedStart();
        plannedEnd = input.plannedEnd();
        expectedCompletionDate = input.expectedCompletionDate();
        changed(now);
    }

    /**
     * Проверяет и применяет статус задачи, не относящейся к строительным работам.
     */
    public void ordinaryStatus(String next, String reason, LocalDate expected, Instant now, ZoneId zone) {
        require(next != null && Set.of("OPEN", "IN_PROGRESS", "BLOCKED", "IN_REVIEW", "COMPLETED").contains(next),
            "Недопустимый статус задачи.");
        require(!next.equals("BLOCKED") || reason != null && !reason.isBlank(), "Укажите причину блокировки.");
        if (next.equals(status) && Objects.equals(expected, expectedCompletionDate)
            && Objects.equals(blockedReason, reason)) {
            return;
        }
        status = next;
        blockedReason = next.equals("BLOCKED") ? reason : null;
        expectedCompletionDate = expected;
        if (actualStart == null && !"OPEN".equals(next)) {
            actualStart = LocalDate.ofInstant(now, zone);
        }
        actualEnd = "COMPLETED".equals(next) ? LocalDate.ofInstant(now, zone) : null;
        progress = actualEnd == null ? BigDecimal.ZERO : FULL_PROGRESS;
        changed(now);
    }

    /**
     * Назначает участника или исполнителя на указанный ресурс проекта с проверкой полномочий.
     */
    public void assign(UUID member, Instant now) {
        assigneeMemberId = member;
        changed(now);
    }

    /**
     * Пересчитывает показатель выполнения задачи по имеющимся данным.
     */
    private void calculate() {
        progress = completedVolume.movePointRight(PERCENT_DECIMAL_SHIFT).divide(plannedVolume, PROGRESS_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Сохраняет проверенные данные о выполнении строительных работ за смену.
     */
    public void recordProgress(BigDecimal delta, LocalDate date, Instant now) {
        conflict(!Set.of("ON_REVIEW", "ACCEPTED").contains(status), "Объём уже передан на приёмку.");
        require(delta.signum() > 0 && completedVolume.add(delta).compareTo(plannedVolume) <= 0,
            "Объём должен быть положительным и не больше остатка.");
        completedVolume = completedVolume.add(delta);
        calculate();
        status = "IN_PROGRESS";
        if (actualStart == null || date.isBefore(actualStart)) {
            actualStart = date;
        }
        if (completedVolume.compareTo(plannedVolume) == 0) {
            actualEnd = date;
        }
        changed(now);
    }

    /**
     * Сохраняет решение по результатам проверки и соответствующий комментарий.
     */
    public void review(String action, String reason, Instant now) {
        if (action.equals("submit")) {
            conflict("IN_PROGRESS".equals(status) && completedVolume.compareTo(plannedVolume) == 0,
                "Для приёмки нужно выполнить весь объём.");
            status = "ON_REVIEW";
        } else {
            conflict("ON_REVIEW".equals(status), "Работа не на приёмке.");
            status = "accept".equals(action) ? "ACCEPTED" : "IN_PROGRESS";
            reviewComment = reason;
        }
        changed(now);
    }

    /**
     * Публикует уведомления после изменения состава участников проекта.
     */
    public void changed(Instant now) {
        updatedAt = now;
        aiStatus = "PENDING";
        aiAttempts = 0;
        aiClaimToken = null;
        aiNextAttemptAt = aiLeaseUntil = null;
        aiLastError = null;
    }

    /**
     * Проверяет наличие действующего резервирования анализа задачи.
     */
    public boolean busy(Instant now) {
        return aiLeaseUntil != null && now.isBefore(aiLeaseUntil);
    }

    /**
     * Резервирует анализ связанной группы задач на ограниченное время.
     */
    public void claim(UUID token, Instant now, Duration leaseDuration) {
        aiClaimToken = token;
        aiStatus = "PROCESSING";
        aiLeaseUntil = now.plus(leaseDuration);
        aiAttempts++;
    }

    /**
     * Освобождает резервирование анализа, если входные данные не изменились.
     */
    public void unchanged(Duration refreshInterval) {
        aiAttempts = 0;
        aiNextAttemptAt = aiAnalyzedAt.plus(refreshInterval);
        aiLastError = null;
        release("ANALYZED");
    }

    /**
     * Отмечает анализ задачи успешным и освобождает его резервирование.
     */
    public void finish(Instant now, String hash, Duration refreshInterval) {
        aiInputHash = hash;
        aiAnalyzedAt = now;
        aiAttempts = 0;
        aiNextAttemptAt = now.plus(refreshInterval);
        aiLastError = null;
        release("ANALYZED");
    }

    /**
     * Фиксирует ошибку анализа и назначает время следующей попытки.
     */
    public void fail(Instant now, int maxAttempts, Duration retryInterval, Duration refreshInterval) {
        aiLastError = "Не удалось выполнить анализ";
        boolean attemptsExhausted = aiAttempts >= maxAttempts;
        aiNextAttemptAt = now.plus(attemptsExhausted ? refreshInterval : retryInterval.multipliedBy(aiAttempts));
        release(attemptsExhausted ? "FAILED" : "RETRY");
    }

    /**
     * Освобождает резервирование анализа задачи и устанавливает следующее состояние.
     */
    public void release(String state) {
        aiStatus = state;
        aiClaimToken = null;
        aiLeaseUntil = null;
    }
}
