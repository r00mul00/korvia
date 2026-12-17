package com.korvia.backend.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Edição completa do projeto (PUT).
 * ownerId é opcional: quando ausente, o responsável atual é mantido.
 */
public record UpdateProjectRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 2000) String description,
        LocalDate startDate,
        LocalDate dueDate,
        UUID ownerId) {
}
