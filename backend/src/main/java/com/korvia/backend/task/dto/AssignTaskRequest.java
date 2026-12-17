package com.korvia.backend.task.dto;

import java.util.UUID;

/** assigneeId nulo remove o responsável atual. */
public record AssignTaskRequest(UUID assigneeId) {
}
