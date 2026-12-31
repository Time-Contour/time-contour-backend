package com.timecontour.shared;

import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import lombok.Getter;

/** Единые правила фоновой очереди для задач и сменных отчётов. */
@Getter
@MappedSuperclass
public abstract class AnalysisState {
    /** Версия всей строки после flush однозначно определяет владельца попытки. */
    @Version
    private long lockVersion;

    @Enumerated(EnumType.STRING)
    private AiAnalysisStatus aiStatus = AiAnalysisStatus.PENDING;

    private Instant aiAnalyzedAt;

    /** Окончание аренды для PROCESSING или начало следующей попытки для RETRY. */
    private Instant aiAvailableAt;

    private int aiAttempts;

    /** Изменение содержимого отменяет предыдущую попытку и возвращает запись в очередь. */
    protected void resetAnalysis() {
        aiStatus = AiAnalysisStatus.PENDING;
        aiAttempts = 0;
        aiAvailableAt = null;
    }

    /** Повторно резервирует просроченную запись только при наличии оставшихся попыток. */
    public boolean claim(Instant now, Duration leaseDuration, int maxAttempts) {
        if (aiStatus == AiAnalysisStatus.FAILED || aiStatus == AiAnalysisStatus.ANALYZED
            || aiAvailableAt != null && aiAvailableAt.isAfter(now)) {
            return false;
        }
        if (aiAttempts >= maxAttempts) {
            aiStatus = AiAnalysisStatus.FAILED;
            aiAvailableAt = null;
            return false;
        }
        aiStatus = AiAnalysisStatus.PROCESSING;
        aiAvailableAt = now.plus(leaseDuration);
        aiAttempts++;
        return true;
    }

    /** Пакет теряет право менять запись после редактирования или новой попытки. */
    public boolean ownedBy(Long reservedVersion) {
        return aiStatus == AiAnalysisStatus.PROCESSING && reservedVersion != null && lockVersion == reservedVersion;
    }

    /** Запрещает сохранение результата за пределами срока аренды. */
    public boolean busy(Instant now) {
        return aiStatus == AiAnalysisStatus.PROCESSING && aiAvailableAt != null && now.isBefore(aiAvailableAt);
    }

    /** Завершает проверенный анализ и освобождает запись. */
    public void finish(Instant now) {
        aiAnalyzedAt = now;
        aiAttempts = 0;
        aiAvailableAt = null;
        aiStatus = AiAnalysisStatus.ANALYZED;
    }

    /** Назначает повтор с растущей задержкой либо завершает обработку после последней ошибки. */
    public void fail(Instant now, int maxAttempts, Duration retryInterval) {
        boolean exhausted = aiAttempts >= maxAttempts;
        aiStatus = exhausted ? AiAnalysisStatus.FAILED : AiAnalysisStatus.RETRY;
        aiAvailableAt = exhausted ? null : now.plus(retryInterval.multipliedBy(aiAttempts));
    }

    /** Компенсирует попытку, если изменился контекст пакета во время анализа. */
    public void discardClaim() {
        aiAttempts = Math.max(0, aiAttempts - 1);
        aiAvailableAt = null;
        aiStatus = AiAnalysisStatus.PENDING;
    }
}
