package com.korvia.backend.notification;

/** Motivo da notificação. Gravado como texto; a migration V7 limita os valores aceitos. */
public enum NotificationType {
    TASK_ASSIGNED,
    COMMENT_ADDED,
    DUE_SOON
}
