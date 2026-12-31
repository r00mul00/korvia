package com.korvia.backend.task.dto;

import java.util.UUID;

public record AssignTaskRequest(UUID assigneeId) {
}
