package com.timecontour.reports.internal.entity;

import jakarta.persistence.*;
import java.time.*;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import org.hibernate.annotations.OptimisticLock;

/** Сменный отчёт и состояние его независимого AI-анализа. */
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
    private String aiStatus = "PENDING";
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

    protected ShiftReport() {}

    public ShiftReport(UUID projectId, UUID authorMemberId, LocalDate reportDate, String description, Instant now) {
        this.projectId = projectId;
        this.authorMemberId = authorMemberId;
        this.reportDate = reportDate;
        this.description = description;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Сбрасывает состояние AI только после изменения содержимого отчёта. */
    public void edit(String description, boolean tasksChanged, Instant now) {
        if (Objects.equals(this.description, description) && !tasksChanged) {
            return;
        }
        this.description = description;
        updatedAt = now;
        aiStatus = "PENDING";
        aiAttempts = 0;
        aiInputHash = null;
        aiLastError = null;
        aiNextAttemptAt = null;
        aiClaimToken = null;
        aiLeaseUntil = null;
    }

    /** Проверяет доступность отчёта для резервирования. */
    public boolean eligible(Instant now, int maxAttempts, Duration retryInterval) {
        if ("FAILED".equals(aiStatus) || "ANALYZED".equals(aiStatus)
            || aiLeaseUntil != null && aiLeaseUntil.isAfter(now)) {
            return false;
        }
        if (aiAttempts >= maxAttempts) {
            fail(now, maxAttempts, retryInterval);
            return false;
        }
        return switch (aiStatus) {
            case "PENDING", "PROCESSING" -> true;
            case "RETRY" -> aiNextAttemptAt != null && !aiNextAttemptAt.isAfter(now);
            default -> false;
        };
    }

    /** Резервирует отчёт для одного запуска анализа. */
    public void claim(UUID claimToken, Instant now, Duration leaseDuration) {
        aiStatus = "PROCESSING";
        aiClaimToken = claimToken;
        aiLeaseUntil = now.plus(leaseDuration);
        aiAttempts++;
    }

    /** Проверяет, что результат принадлежит действующему резервированию. */
    public boolean owned(UUID claimToken, Instant now) {
        return claimToken.equals(aiClaimToken) && aiLeaseUntil != null && aiLeaseUntil.isAfter(now);
    }

    /** Фиксирует успешную проверку и освобождает резервирование. */
    public void finish(Instant now, String inputHash) {
        aiAnalyzedAt = now;
        aiInputHash = inputHash;
        aiAttempts = 0;
        aiLastError = null;
        aiNextAttemptAt = null;
        release("ANALYZED");
    }

    /** Назначает повторную попытку либо окончательно завершает текущую версию. */
    public void fail(Instant now, int maxAttempts, Duration retryInterval) {
        boolean exhausted = aiAttempts >= maxAttempts;
        aiLastError = "Не удалось выполнить анализ";
        aiNextAttemptAt = exhausted ? null : now.plus(retryInterval.multipliedBy(aiAttempts));
        release(exhausted ? "FAILED" : "RETRY");
    }

    /** Отбрасывает устаревший результат, не расходуя попытку новой версии. */
    public void stale() {
        aiAttempts = Math.max(0, aiAttempts - 1);
        aiNextAttemptAt = null;
        release("PENDING");
    }

    private void release(String status) {
        aiStatus = status;
        aiClaimToken = null;
        aiLeaseUntil = null;
    }
}
