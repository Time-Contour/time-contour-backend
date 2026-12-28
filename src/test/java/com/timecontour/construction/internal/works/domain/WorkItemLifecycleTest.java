package com.timecontour.construction.internal.works.domain;

import com.timecontour.construction.internal.domain.ConstructionRuleViolationException;
import com.timecontour.construction.internal.projects.domain.Project;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;

class WorkItemLifecycleTest {

    @Test
    void reportProgressAndAcceptanceFollowValidStateTransitions() {
        WorkItem work = newWorkItem();

        work.recordProgress(new BigDecimal("10"));
        assertEquals(WorkStatus.IN_PROGRESS, work.getStatus());
        assertEquals(new BigDecimal("10"), work.getCompletedVolume());

        work.submitForReview();
        assertEquals(WorkStatus.ON_REVIEW, work.getStatus());

        work.returnForRevision("  Проверить качество поверхности  ");
        assertEquals(WorkStatus.IN_PROGRESS, work.getStatus());
        assertEquals("Проверить качество поверхности", work.getReviewComment());

        work.submitForReview();
        work.accept();
        assertEquals(WorkStatus.ACCEPTED, work.getStatus());
        assertNull(work.getReviewComment());
    }

    @Test
    void incompleteWorkCannotBeSubmittedForReview() {
        WorkItem work = newWorkItem();
        work.recordProgress(new BigDecimal("5"));

        assertThrows(ConstructionRuleViolationException.class, work::submitForReview);
    }

    @Test
    void completedVolumeCannotExceedPlanOrChangeAfterReview() {
        WorkItem work = newWorkItem();

        assertThrows(
                ConstructionRuleViolationException.class,
                () -> work.recordProgress(new BigDecimal("11"))
        );

        work.recordProgress(new BigDecimal("10"));
        work.submitForReview();

        assertThrows(
                ConstructionRuleViolationException.class,
                () -> work.recordProgress(BigDecimal.ONE)
        );
    }

    @Test
    void acceptanceIsAllowedOnlyFromReviewState() {
        WorkItem work = newWorkItem();

        assertThrows(ConstructionRuleViolationException.class, work::accept);
    }

    private static WorkItem newWorkItem() {
        Project project = Project.builder()
                .code("TEST")
                .name("Test project")
                .planStartDate(LocalDate.of(2026, 12, 1))
                .planEndDate(LocalDate.of(2026, 12, 31))
                .timezone("UTC")
                .build();

        return WorkItem.builder()
                .project(project)
                .code("W-001")
                .title("Test work")
                .unit("м")
                .plannedVolume(new BigDecimal("10"))
                .completedVolume(BigDecimal.ZERO)
                .planStartDate(LocalDate.of(2026, 12, 1))
                .planEndDate(LocalDate.of(2026, 12, 20))
                .status(WorkStatus.PLANNED)
                .build();
    }
}
