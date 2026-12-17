package com.korvia.backend.task.dto;

import com.korvia.backend.task.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record ChangeStatusRequest(@NotNull TaskStatus status) {
}
