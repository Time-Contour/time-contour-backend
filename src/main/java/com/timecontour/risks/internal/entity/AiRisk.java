package com.timecontour.risks.internal.entity;

import com.timecontour.ai.api.dto.RiskFinding;
import com.timecontour.ai.api.dto.RiskRecommendation;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "ai_risk")
@NoArgsConstructor
public class AiRisk {
    public enum Status {OPEN, ACKNOWLEDGED, IN_PROGRESS, RESOLVED}

    public enum Severity {LOW, MEDIUM, HIGH, CRITICAL}

    public record Related(List<UUID> causeTaskIds, List<UUID> affectedTaskIds) {
    }

    @Id
    @GeneratedValue
    private UUID id;

    @Version
    private long version;

    private UUID projectId;

    private String title;

    private String description;

    private String potentialConsequences;

    private String fingerprint;

    @Enumerated(EnumType.STRING)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    private Status status;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> evidence;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<RiskRecommendation> recommendations;

    @JdbcTypeCode(SqlTypes.JSON)
    private Related relatedTasks;

    @Column(name = "is_current")
    private boolean current;

    private Instant createdAt;

    private Instant updatedAt;

    /**
     * Создаёт актуальную версию риска по результату AI-анализа, учитывая предыдущую версию при её наличии.
     *
     * @param projectId идентификатор проекта
     * @param fingerprint устойчивый отпечаток двух наборов связанных задач
     * @param finding проверенный результат обнаружения риска
     * @param old предыдущая версия риска или {@code null}
     * @param now момент выявления риска
     */
    public AiRisk(UUID projectId, String fingerprint, RiskFinding finding, AiRisk old, Instant now) {
        this.projectId = projectId;
        severity = Severity.valueOf(finding.severity());
        title = finding.title();
        description = finding.description();
        potentialConsequences = finding.potentialConsequences();
        evidence = finding.evidence();
        recommendations = finding.recommendations();
        relatedTasks = new Related(finding.causeTaskIds(), finding.affectedTaskIds());
        this.fingerprint = fingerprint;
        current = true;
        status = old == null || old.status == Status.RESOLVED && severity.compareTo(old.severity) > 0 ? Status.OPEN : old.status;
        createdAt = updatedAt = now;
    }

    /**
     * Переводит предыдущую запись риска в историю.
     */
    public void retire(Instant now) {
        current = false;
        updatedAt = now;
    }

    /**
     * Обновляет статус риска и время его изменения; полномочия проверяются сервисным слоем.
     */
    public void change(Status next, Instant now) {
        status = next;
        updatedAt = now;
    }
}
