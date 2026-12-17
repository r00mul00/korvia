package com.korvia.backend.project.dto;

import com.korvia.backend.project.ProjectRole;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AddMemberRequest(
        @NotNull UUID userId,
        @NotNull ProjectRole role) {
}
