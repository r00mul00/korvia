package com.korvia.backend.task;

import java.util.UUID;

/**
 * Filtros da listagem de tarefas. Campos nulos não filtram.
 * includeArchived = false por padrão: tarefas arquivadas só aparecem quando pedidas.
 */
public record TaskFilter(
        TaskStatus status,
        TaskPriority priority,
        UUID assigneeId,
        String title,
        boolean includeArchived) {
}
