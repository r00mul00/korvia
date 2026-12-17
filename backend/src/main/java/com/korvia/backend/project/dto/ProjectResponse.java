package com.korvia.backend.project.dto;

import com.korvia.backend.project.Project;
import com.korvia.backend.project.ProjectStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Visão pública do projeto. Usa version para o cliente enviar de volta na próxima edição, se quiser. */
public record ProjectResponse(
        UUID id,
        String name,
        String description,
        ProjectStatus status,
        LocalDate startDate,
        LocalDate dueDate,
        UUID ownerId,
        String ownerName,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    /** Deve ser chamado dentro da transação do Service, porque acessa o responsável (carregamento lazy). */
    public static ProjectResponse from(Project project) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getStatus(),
                project.getStartDate(),
                project.getDueDate(),
                project.getOwner().getId(),
                project.getOwner().getFullName(),
                project.getCreatedAt(),
                project.getUpdatedAt(),
                project.getVersion());
    }
}
