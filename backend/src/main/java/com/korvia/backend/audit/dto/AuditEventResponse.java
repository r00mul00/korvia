package com.korvia.backend.audit.dto;

import com.korvia.backend.audit.AuditAction;
import com.korvia.backend.audit.AuditEntityType;
import com.korvia.backend.audit.AuditEvent;

import java.time.Instant;
import java.util.UUID;

/** Visão pública de um registro de auditoria. Nunca traz e-mail nem dados de autenticação. */
public record AuditEventResponse(
        UUID id,
        Instant occurredAt,
        UUID actorId,
        String actorName,
        AuditEntityType entityType,
        UUID entityId,
        AuditAction action,
        String summary) {

    /** Deve ser chamado dentro da transação (acessa o ator, lazy). */
    public static AuditEventResponse from(AuditEvent e) {
        return new AuditEventResponse(
                e.getId(),
                e.getOccurredAt(),
                e.getActor().getId(),
                e.getActor().getFullName(),
                e.getEntityType(),
                e.getEntityId(),
                e.getAction(),
                e.getSummary());
    }
}
