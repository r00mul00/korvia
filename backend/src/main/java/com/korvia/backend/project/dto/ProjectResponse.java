package com.korvia.backend.project.dto;

import com.korvia.backend.project.Project;
import com.korvia.backend.project.ProjectStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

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
