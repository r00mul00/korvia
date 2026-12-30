package com.korvia.backend.notification.dto;

import com.korvia.backend.notification.Notification;
import com.korvia.backend.notification.NotificationType;

import java.time.Instant;
import java.util.UUID;

/**
 * Visão pública da notificação. Não traz título nem texto do comentário:
 * o usuário busca a tarefa pelo taskId, e isso só funciona se ele ainda tiver acesso.
 */
public record NotificationResponse(
        UUID id,
        NotificationType type,
        UUID taskId,
        UUID actorId,
        String actorName,
        boolean read,
        Instant createdAt,
        Instant readAt) {

    /** Deve ser chamado dentro da transação (acessa relações lazy). */
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getType(),
                n.getTask().getId(),
                n.getActor() == null ? null : n.getActor().getId(),
                n.getActor() == null ? null : n.getActor().getFullName(),
                n.isRead(),
                n.getCreatedAt(),
                n.getReadAt());
    }
}
