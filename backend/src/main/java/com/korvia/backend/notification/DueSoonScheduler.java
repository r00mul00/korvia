package com.korvia.backend.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Dispara o alerta de prazo próximo uma vez por dia. O horário pode ser trocado
 * pela propriedade korvia.notifications.due-check-cron (formato cron do Spring).
 */
@Component
public class DueSoonScheduler {

    private static final Logger log = LoggerFactory.getLogger(DueSoonScheduler.class);

    private final NotificationService notificationService;

    public DueSoonScheduler(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "${korvia.notifications.due-check-cron:0 0 8 * * *}")
    public void run() {
        int created = notificationService.dueSoonAlerts(LocalDate.now());
        log.info("Alerta de prazo próximo: {} notificação(ões) criada(s).", created);
    }
}
