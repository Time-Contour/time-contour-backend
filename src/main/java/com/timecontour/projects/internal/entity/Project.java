package com.timecontour.projects.internal.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

@Getter
@Entity
@Table(name = "projects", uniqueConstraints = @UniqueConstraint(name = "projects_code_uq", columnNames = "code"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Project {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 255)
    private String location;

    @Column(length = 1000)
    private String description;

    @Column(name = "plan_start_date", nullable = false)
    private LocalDate planStartDate;

    @Column(name = "plan_end_date", nullable = false)
    private LocalDate planEndDate;

    @Column(nullable = false, length = 80)
    private String timezone;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @CreationTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    private LocalDate aiUsageDay;
    private int aiUsed;
    private int aiDailyLimit;

    /**
     * Атомарно резервирует генерацию или отклоняет запрос при исчерпании суточного лимита.
     */
    public boolean reserve(LocalDate day) {
        if (!day.equals(aiUsageDay)) {
            aiUsageDay = day;
            aiUsed = 0;
        }
        if (aiUsed >= aiDailyLimit) {
            return false;
        }
        aiUsed++;
        return true;
    }

    @Builder
    private Project(String code, String name, String location, String description,
                    LocalDate planStartDate, LocalDate planEndDate, String timezone, int aiDailyLimit) {
        this.code = code;
        this.name = name;
        this.location = location;
        this.description = description;
        this.planStartDate = planStartDate;
        this.planEndDate = planEndDate;
        this.timezone = timezone;
        this.aiDailyLimit = aiDailyLimit;
    }
}
