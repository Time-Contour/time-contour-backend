package com.timecontour.construction.internal.risks.application;

import com.timecontour.construction.internal.risks.domain.service.RiskCalculator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RiskCalculatorTest {

    @Test
    void countsOnlyWeekdays() {
        assertEquals(2, RiskCalculator.countWorkingDays(
                LocalDate.of(2026, 12, 25),
                LocalDate.of(2026, 12, 28)
        ));
    }

    @Test
    void addsWorkingDaysAcrossWeekend() {
        assertEquals(LocalDate.of(2026, 12, 28),
                RiskCalculator.addWorkingDays(LocalDate.of(2026, 12, 25), 1));
    }

    @Test
    void zeroOffsetDoesNotReturnWeekend() {
        assertEquals(LocalDate.of(2026, 12, 28),
                RiskCalculator.addWorkingDays(LocalDate.of(2026, 12, 26), 0));
    }
}
