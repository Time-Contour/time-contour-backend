package com.timecontour.shared;

/**
 * Состояния независимого фонового AI-анализа версии задачи или сменного отчёта.
 */
public enum AiAnalysisStatus {
    PENDING,
    PROCESSING,
    ANALYZED,
    RETRY,
    FAILED
}
