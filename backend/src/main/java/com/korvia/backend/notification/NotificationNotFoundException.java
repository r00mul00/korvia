package com.korvia.backend.notification;

/** Notificação inexistente OU de outro usuário. Ambos respondem 404. */
public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException() {
        super("Notificação não encontrada.");
    }
}
