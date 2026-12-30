package com.korvia.backend.dashboard;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.korvia.backend.common.ValidationRuleException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

/** Regras puras do período do dashboard (sem banco). */
class DashboardPeriodUnitTest {

    @Test
    void sameDayIsValid() {
        LocalDate day = LocalDate.of(2026, 12, 30);
        assertThatCode(() -> DashboardService.validatePeriod(day, day)).doesNotThrowAnyException();
    }

    @Test
    void startAfterEndIsRejected() {
        assertThatThrownBy(() -> DashboardService.validatePeriod(
                LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ValidationRuleException.class);
    }

    @Test
    void exactlyTheMaximumIsValidAndOneDayMoreIsRejected() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        assertThatCode(() -> DashboardService.validatePeriod(start, start.plusDays(365)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> DashboardService.validatePeriod(start, start.plusDays(366)))
                .isInstanceOf(ValidationRuleException.class);
    }
}
