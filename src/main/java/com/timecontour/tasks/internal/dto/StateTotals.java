package com.timecontour.tasks.internal.dto;

import com.timecontour.shared.AiAnalysisStatus;
import java.time.Instant;

/** Агрегаты состояния анализа задач. */
public interface StateTotals {
    /**
     * Возвращает состояние анализа.
     */
    AiAnalysisStatus getState();

    /**
     * Возвращает количество задач.
     */
    long getAmount();

    /**
     * Возвращает время последнего завершённого AI-анализа в группе задач.
     */
    Instant getAnalyzed();

    /**
     * Возвращает количество просроченных задач.
     */
    long getOverdue();

    /**
     * Возвращает количество заблокированных задач.
     */
    long getBlocked();
}
