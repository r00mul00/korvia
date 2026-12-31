package com.korvia.backend.task;

import java.util.UUID;

public record TaskFilter(
        TaskStatus status,
        TaskPriority priority,
        UUID assigneeId,
        String title,
        boolean includeArchived) {
}
