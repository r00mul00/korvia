package com.korvia.backend.project;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.korvia.backend.common.ValidationRuleException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

/** Regra de datas do projeto: o prazo final não pode ser anterior ao início (sem banco). */
class ProjectDatesUnitTest {

    @Test
    void dueDateEqualToStartIsAccepted() {
        LocalDate day = LocalDate.of(2026, 12, 30);
        assertThatCode(() -> ProjectService.validateDates(day, day)).doesNotThrowAnyException();
    }

    @Test
    void missingDatesAreAccepted() {
        assertThatCode(() -> ProjectService.validateDates(null, LocalDate.of(2026, 1, 1)))
                .doesNotThrowAnyException();
        assertThatCode(() -> ProjectService.validateDates(LocalDate.of(2026, 1, 1), null))
                .doesNotThrowAnyException();
    }

    @Test
    void dueDateBeforeStartIsRejected() {
        assertThatThrownBy(() -> ProjectService.validateDates(
                LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ValidationRuleException.class);
    }
}
