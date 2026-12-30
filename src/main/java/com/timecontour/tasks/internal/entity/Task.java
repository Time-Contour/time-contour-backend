package com.timecontour.tasks.internal.entity;

import com.timecontour.shared.AiAnalysisStatus;

import com.timecontour.tasks.internal.dto.TaskInput;
import jakarta.persistence.*;

import java.time.*;
import java.util.*;

import lombok.Getter;
import org.hibernate.annotations.OptimisticLock;

import static com.timecontour.shared.Checks.*;

@Getter
@Entity
@Table(name = "tasks", uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "code"}))
public class Task {
    @Id
    @GeneratedValue
    private UUID id;

    private UUID projectId;

    private UUID departmentId;

    private UUID assigneeMemberId;

    private String code;

    private String title;

    private String description;

    @Enumerated(EnumType.STRING)
    private TaskStatus status;

    private LocalDate plannedStart;

    private LocalDate plannedEnd;

    private String location;

    @Version
    private long version;

    private Instant createdAt;

    private Instant updatedAt;

    @OptimisticLock(excluded = true)
    @Column(name = "ai_analysis_status")
    @Enumerated(EnumType.STRING)
    private AiAnalysisStatus aiStatus = AiAnalysisStatus.PENDING;

    @OptimisticLock(excluded = true)
    private Instant aiAnalyzedAt;

    @OptimisticLock(excluded = true)
    private Instant aiNextAttemptAt;

    @OptimisticLock(excluded = true)
    private Instant aiLeaseUntil;

    @OptimisticLock(excluded = true)
    private UUID aiClaimToken;

    @OptimisticLock(excluded = true)
    private int aiAttempts;

    @OptimisticLock(excluded = true)
    private String aiLastError;

    /**
     * Конструктор для восстановления задачи средствами JPA.
     */
    protected Task() {
    }

    /**
     * Создаёт задачу проекта и фиксирует момент её создания до заполнения плановых данных.
     */
    public Task(UUID projectId, Instant now) {
        this.projectId = projectId;
        createdAt = now;
    }

    /**
     * Проверяет и обновляет плановые параметры задачи.
     */
    public void plan(TaskInput input, Instant now) {
        require(input.plannedStart() == null || !input.plannedStart().isAfter(input.plannedEnd()),
            "Проверьте сроки.");
        TaskStatus nextStatus = input.status() == null
            ? (status == null ? TaskStatus.OPEN : status) : TaskStatus.parse(input.status());
        String nextCode = input.code().strip();
        String nextTitle = input.title().strip();
        if (Objects.equals(departmentId, input.departmentId()) && Objects.equals(code, nextCode)
            && Objects.equals(title, nextTitle) && Objects.equals(description, input.description())
            && Objects.equals(plannedStart, input.plannedStart()) && Objects.equals(plannedEnd, input.plannedEnd())
            && Objects.equals(location, input.location()) && Objects.equals(status, nextStatus)) {
            return;
        }
        departmentId = input.departmentId();
        code = nextCode;
        title = nextTitle;
        description = input.description();
        plannedStart = input.plannedStart();
        plannedEnd = input.plannedEnd();
        location = input.location();
        status = nextStatus;
        changed(now);
    }

    /**
     * Сохраняет статус и возвращает задачу в очередь только при его изменении.
     */
    public void changeStatus(TaskStatus nextStatus, Instant now) {
        require(nextStatus != null, "Недопустимый статус задачи.");
        if (!nextStatus.equals(status)) {
            status = nextStatus;
            changed(now);
        }
    }

    /**
     * Назначает исполнителя и сбрасывает анализ при изменении назначения.
     */
    public void assign(UUID memberId, Instant now) {
        if (!Objects.equals(assigneeMemberId, memberId)) {
            assigneeMemberId = memberId;
            changed(now);
        }
    }

    /**
     * Фиксирует изменение бизнес-данных задачи, отменяет текущее резервирование AI и сбрасывает число попыток.
     *
     * @param now момент изменения задачи
     */
    public void changed(Instant now) {
        updatedAt = now;
        aiStatus = AiAnalysisStatus.PENDING;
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
     * Резервирует анализ задачи на ограниченное время и увеличивает число попыток.
     *
     * @param token маркер текущего пакета анализа
     * @param now момент резервирования
     * @param leaseDuration срок действия аренды
     * @throws IllegalStateException если версия задачи имеет статус FAILED
     */
    public void claim(UUID token, Instant now, Duration leaseDuration) {
        if (aiStatus == AiAnalysisStatus.FAILED) {
            throw new IllegalStateException("Нельзя резервировать задачу с исчерпанными попытками.");
        }
        aiClaimToken = token;
        aiStatus = AiAnalysisStatus.PROCESSING;
        aiLeaseUntil = now.plus(leaseDuration);
        aiAttempts++;
    }

    /**
     * Отмечает анализ задачи успешным и освобождает его резервирование.
     */
    public void finish(Instant now) {
        aiAnalyzedAt = now;
        aiAttempts = 0;
        aiNextAttemptAt = null;
        aiLastError = null;
        release(AiAnalysisStatus.ANALYZED);
    }

    /**
     * Фиксирует ошибку анализа и назначает время следующей попытки.
     */
    public void fail(Instant now, int maxAttempts, Duration retryInterval) {
        aiLastError = "Не удалось выполнить анализ";
        boolean attemptsExhausted = aiAttempts >= maxAttempts;
        aiNextAttemptAt = attemptsExhausted ? null : now.plus(retryInterval.multipliedBy(aiAttempts));
        release(attemptsExhausted ? AiAnalysisStatus.FAILED : AiAnalysisStatus.RETRY);
    }

    /**
     * Освобождает устаревшее резервирование, компенсирует попытку текущего запуска и возвращает задачу в PENDING.
     */
    public void discardClaim() {
        aiAttempts = Math.max(0, aiAttempts - 1);
        aiNextAttemptAt = null;
        release(AiAnalysisStatus.PENDING);
    }

    /**
     * Устанавливает состояние анализа и освобождает маркер и срок резервирования.
     */
    public void release(AiAnalysisStatus state) {
        aiStatus = state;
        aiClaimToken = null;
        aiLeaseUntil = null;
    }
}
