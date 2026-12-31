package com.korvia.backend.task.dto;

import com.korvia.backend.task.Task;
import com.korvia.backend.task.TaskPriority;
import com.korvia.backend.task.TaskStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TaskResponse(
        UUID id,
        UUID projectId,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        LocalDate dueDate,
        boolean overdue,
        Instant completedAt,
        UUID creatorId,
        UUID assigneeId,
        String assigneeName,
        boolean archived,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public static TaskResponse from(Task task, LocalDate today) {
        return new TaskResponse(
                task.getId(),
                task.getProject().getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                task.isOverdueOn(today),
                task.getCompletedAt(),
                task.getCreator().getId(),
                task.getAssignee() == null ? null : task.getAssignee().getId(),
                task.getAssignee() == null ? null : task.getAssignee().getFullName(),
                task.isArchived(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                task.getVersion());
    }
}
