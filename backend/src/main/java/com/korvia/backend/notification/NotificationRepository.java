package com.korvia.backend.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findByRecipientId(UUID recipientId, Pageable pageable);

    Page<Notification> findByRecipientIdAndReadAtIsNull(UUID recipientId, Pageable pageable);

    long countByRecipientIdAndReadAtIsNull(UUID recipientId);

    /** Busca só pelo destinatário: notificação de outro usuário responde 404, como se não existisse. */
    Optional<Notification> findByIdAndRecipientId(UUID id, UUID recipientId);

    /**
     * Insere a notificação se ainda não existir para o destinatário (ON CONFLICT).
     * Retorna 1 quando inseriu e 0 quando já existia. Seguro mesmo com duas transações concorrentes.
     */
    @Modifying
    @Query(value = """
            INSERT INTO notifications (id, recipient_id, type, task_id, actor_id, dedupe_key, created_at)
            VALUES (:id, :recipientId, :type, :taskId, :actorId, :dedupeKey, :createdAt)
            ON CONFLICT (recipient_id, dedupe_key) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id,
                       @Param("recipientId") UUID recipientId,
                       @Param("type") String type,
                       @Param("taskId") UUID taskId,
                       @Param("actorId") UUID actorId,
                       @Param("dedupeKey") String dedupeKey,
                       @Param("createdAt") Instant createdAt);
}
