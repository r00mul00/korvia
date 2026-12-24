package com.korvia.backend.comment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Texto do comentário, usado na criação e na edição. */
public record CommentRequest(@NotBlank @Size(max = 2000) String body) {
}
