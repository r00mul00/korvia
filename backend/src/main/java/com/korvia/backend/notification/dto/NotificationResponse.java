package com.korvia.backend.notification.dto;

import com.korvia.backend.notification.Notification;
import com.korvia.backend.notification.NotificationType;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        NotificationType type,
        UUID taskId,
        UUID actorId,
        String actorName,
        boolean read,
        Instant createdAt,
        Instant readAt) {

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
