package com.korvia.backend.task;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * O título digitado pelo usuário é pesquisado como texto literal.
 * % e _ viram texto comum, e ! (o caractere de escape) também é escapado.
 */
class TaskSearchEscapeUnitTest {

    @Test
    void escapesLikeWildcardsAndTheEscapeCharacter() {
        assertThat(TaskService.escapeLike("100%")).isEqualTo("100!%");
        assertThat(TaskService.escapeLike("a_b")).isEqualTo("a!_b");
        assertThat(TaskService.escapeLike("wow!")).isEqualTo("wow!!");
    }

    @Test
    void leavesOrdinaryTextUntouched() {
        assertThat(TaskService.escapeLike("relatório mensal")).isEqualTo("relatório mensal");
    }
}
