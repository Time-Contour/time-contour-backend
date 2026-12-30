package com.timecontour.reports.internal.entity;

import com.timecontour.shared.AiAnalysisStatus;

import jakarta.persistence.*;

import java.time.*;
import java.util.Objects;
import java.util.UUID;

import lombok.Getter;
import org.hibernate.annotations.OptimisticLock;

/**
 * Сменный отчёт и состояние его независимого AI-анализа.
 */
@Entity
@Getter
@Table(name = "shift_reports")
public class ShiftReport {
    @Id
    @GeneratedValue
    private UUID id;

    private UUID projectId;

    private UUID authorMemberId;

    private LocalDate reportDate;

    private String description;

    private Instant createdAt;

    private Instant updatedAt;

    @OptimisticLock(excluded = true)
    @Enumerated(EnumType.STRING)
    private AiAnalysisStatus aiStatus = AiAnalysisStatus.PENDING;

    @OptimisticLock(excluded = true)
    private String aiInputHash;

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

    @Version
    private long version;

    /**
     * Конструктор для восстановления сменного отчёта средствами JPA.
     */
    protected ShiftReport() {
    }

    /**
     * Создаёт новый сменный отчёт со статусом ожидания AI-анализа.
     *
     * @param projectId идентификатор проекта
     * @param authorMemberId идентификатор автора среди участников проекта
     * @param reportDate календарная дата смены по часовому поясу проекта
     * @param description описание результатов смены
     * @param now момент создания отчёта
     */
    public ShiftReport(UUID projectId, UUID authorMemberId, LocalDate reportDate, String description, Instant now) {
        this.projectId = projectId;
        this.authorMemberId = authorMemberId;
        this.reportDate = reportDate;
        this.description = description;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * Обновляет описание отчёта и возвращает его в очередь AI только при реальном изменении описания или состава связанных задач.
     *
     * @param description новое описание смены
     * @param tasksChanged признак изменения состава связанных задач
     * @param now момент изменения
     */
    public void edit(String description, boolean tasksChanged, Instant now) {
        if (Objects.equals(this.description, description) && !tasksChanged) {
            return;
        }
        this.description = description;
        updatedAt = now;
        aiStatus = AiAnalysisStatus.PENDING;
        aiAttempts = 0;
        aiInputHash = null;
        aiLastError = null;
        aiNextAttemptAt = null;
        aiClaimToken = null;
        aiLeaseUntil = null;
    }

    /**
     * Проверяет возможность резервирования версии отчёта с учётом его статуса, срока аренды и числа попыток.
     * Если исчерпан лимит попыток, переводит отчёт в FAILED.
     *
     * @param now момент проверки
     * @param maxAttempts максимальное число попыток
     * @param retryInterval базовый интервал повторной попытки
     * @return {@code true}, если отчёт готов к новому резервированию
     */
    public boolean eligible(Instant now, int maxAttempts, Duration retryInterval) {
        if (aiStatus == AiAnalysisStatus.FAILED || aiStatus == AiAnalysisStatus.ANALYZED
            || aiLeaseUntil != null && aiLeaseUntil.isAfter(now)) {
            return false;
        }
        if (aiAttempts >= maxAttempts) {
            fail(now, maxAttempts, retryInterval);
            return false;
        }
        return switch (aiStatus) {
            case PENDING, PROCESSING -> true;
            case RETRY -> aiNextAttemptAt != null && !aiNextAttemptAt.isAfter(now);
            default -> false;
        };
    }

    /**
     * Резервирует отчёт для текущего запуска анализа и увеличивает счётчик попыток.
     *
     * @param claimToken уникальный маркер резервирования
     * @param now момент резервирования
     * @param leaseDuration срок действия резервирования
     */
    public void claim(UUID claimToken, Instant now, Duration leaseDuration) {
        aiStatus = AiAnalysisStatus.PROCESSING;
        aiClaimToken = claimToken;
        aiLeaseUntil = now.plus(leaseDuration);
        aiAttempts++;
    }

    /**
     * Проверяет принадлежность отчёта текущему запуску и срок его резервирования.
     *
     * @param claimToken маркер текущего запуска
     * @param now момент проверки
     * @return {@code true}, если маркер совпадает и аренда ещё действует
     */
    public boolean owned(UUID claimToken, Instant now) {
        return claimToken.equals(aiClaimToken) && aiLeaseUntil != null && aiLeaseUntil.isAfter(now);
    }

    /**
     * Фиксирует успешное завершение анализа, сохраняет отпечаток входных данных и сбрасывает попытки.
     *
     * @param now момент завершения анализа
     * @param inputHash SHA-256 входных данных анализа
     */
    public void finish(Instant now, String inputHash) {
        aiAnalyzedAt = now;
        aiInputHash = inputHash;
        aiAttempts = 0;
        aiLastError = null;
        aiNextAttemptAt = null;
        release(AiAnalysisStatus.ANALYZED);
    }

    /**
     * Фиксирует ошибку версии отчёта, назначая RETRY с нарастающим интервалом либо окончательный FAILED.
     *
     * @param now момент ошибки
     * @param maxAttempts максимальное число попыток
     * @param retryInterval базовый интервал между попытками
     */
    public void fail(Instant now, int maxAttempts, Duration retryInterval) {
        boolean exhausted = aiAttempts >= maxAttempts;
        aiLastError = "Не удалось выполнить анализ";
        aiNextAttemptAt = exhausted ? null : now.plus(retryInterval.multipliedBy(aiAttempts));
        release(exhausted ? AiAnalysisStatus.FAILED : AiAnalysisStatus.RETRY);
    }

    /**
     * Освобождает устаревшее резервирование, возвращает отчёт в PENDING и компенсирует попытку текущего запуска.
     */
    public void stale() {
        aiAttempts = Math.max(0, aiAttempts - 1);
        aiNextAttemptAt = null;
        release(AiAnalysisStatus.PENDING);
    }

    /**
     * Устанавливает итоговое состояние анализа и освобождает маркер и срок резервирования.
     */
    private void release(AiAnalysisStatus status) {
        aiStatus = status;
        aiClaimToken = null;
        aiLeaseUntil = null;
    }
}
