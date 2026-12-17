package com.korvia.backend.task.dto;

import com.korvia.backend.task.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Edição dos dados da tarefa. Status e responsável têm endpoints próprios (regras diferentes). */
public record UpdateTaskRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 5000) String description,
        @NotNull TaskPriority priority,
        LocalDate dueDate) {
}
