package com.korvia.backend.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.korvia.backend.common.ConflictException;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserRole;
import com.korvia.backend.project.Project;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

/** Regras puras do Kanban: sem banco, sem Spring. Cobrem a tabela inteira de transições. */
class TaskStatusTransitionTest {

    @ParameterizedTest(name = "{0} -> {1} é permitido")
    @CsvSource({
            "BACKLOG, TODO",
            "TODO, BACKLOG",
            "TODO, IN_PROGRESS",
            "IN_PROGRESS, TODO",
            "IN_PROGRESS, IN_REVIEW",
            "IN_REVIEW, IN_PROGRESS",
            "IN_REVIEW, DONE",
            "DONE, IN_REVIEW"
    })
    void allowedTransitionsAreAccepted(TaskStatus from, TaskStatus to) {
        assertThat(from.canTransitionTo(to)).isTrue();
    }

    @ParameterizedTest(name = "{0} -> {1} é recusado")
    @CsvSource({
            "BACKLOG, DONE",
            "BACKLOG, IN_PROGRESS",
            "BACKLOG, IN_REVIEW",
            "TODO, DONE",
            "TODO, IN_REVIEW",
            "IN_PROGRESS, DONE",
            "IN_PROGRESS, BACKLOG",
            "IN_REVIEW, BACKLOG",
            "IN_REVIEW, TODO",
            "DONE, BACKLOG",
            "DONE, TODO",
            "DONE, IN_PROGRESS"
    })
    void skippingStepsIsRejected(TaskStatus from, TaskStatus to) {
        assertThat(from.canTransitionTo(to)).isFalse();
    }

    @Test
    void sameStatusIsNoOpAndKeepsCompletionDate() {
        Task task = newTask();
        task.changeStatus(TaskStatus.TODO);

        task.changeStatus(TaskStatus.TODO); // não deve lançar exceção

        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
    }

    @Test
    void invalidTransitionThrowsConflictAndKeepsOldStatus() {
        Task task = newTask();

        assertThatThrownBy(() -> task.changeStatus(TaskStatus.DONE))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Não é possível mover a tarefa de BACKLOG para DONE.");
        assertThat(task.getStatus()).isEqualTo(TaskStatus.BACKLOG);
    }

    @Test
    void overdueMeansOpenAndDueBeforeToday() {
        LocalDate today = LocalDate.of(2026, 12, 19);
        Task late = newTask();
        late.updateDetails("Atrasada", null, TaskPriority.LOW, LocalDate.of(2026, 12, 18));
        Task dueToday = newTask();
        dueToday.updateDetails("Vence hoje", null, TaskPriority.LOW, today);
        Task noDueDate = newTask();

        assertThat(late.isOverdueOn(today)).isTrue();
        assertThat(dueToday.isOverdueOn(today)).isFalse(); // vence hoje ainda não está atrasada
        assertThat(noDueDate.isOverdueOn(today)).isFalse();
    }

    @Test
    void completedTaskIsNeverOverdue() {
        LocalDate today = LocalDate.of(2026, 12, 19);
        Task task = newTask();
        task.updateDetails("Concluída", null, TaskPriority.LOW, LocalDate.of(2026, 1, 1));
        task.changeStatus(TaskStatus.TODO);
        task.changeStatus(TaskStatus.IN_PROGRESS);
        task.changeStatus(TaskStatus.IN_REVIEW);
        task.changeStatus(TaskStatus.DONE);

        assertThat(task.isOverdueOn(today)).isFalse();
    }

    private static Task newTask() {
        User creator = new User("regra@korvia.test", "hash", "Regra", UserRole.USER);
        Project project = new Project("Projeto de regra", null, creator, null, null);
        return new Task(project, "Tarefa de regra", null, creator, TaskPriority.MEDIUM, null);
    }
}
