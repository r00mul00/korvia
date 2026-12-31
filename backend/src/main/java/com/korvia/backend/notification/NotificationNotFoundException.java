package com.korvia.backend.notification;

public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException() {
        super("Notificação não encontrada.");
    }
}
