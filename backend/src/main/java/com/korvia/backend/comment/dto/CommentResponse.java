package com.korvia.backend.comment.dto;

import com.korvia.backend.comment.TaskComment;

import java.time.Instant;
import java.util.UUID;

/**
 * Visão pública do comentário. Só o nome do autor é exposto, nunca o e-mail.
 * edited indica se o texto foi alterado depois de publicado.
 */
public record CommentResponse(
        UUID id,
        UUID taskId,
        UUID authorId,
        String authorName,
        String body,
        boolean edited,
        Instant createdAt,
        Instant editedAt) {

    /** Deve ser chamado dentro da transação (acessa relações lazy). */
    public static CommentResponse from(TaskComment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getTask().getId(),
                comment.getAuthor().getId(),
                comment.getAuthor().getFullName(),
                comment.getBody(),
                comment.getEditedAt() != null,
                comment.getCreatedAt(),
                comment.getEditedAt());
    }
}
