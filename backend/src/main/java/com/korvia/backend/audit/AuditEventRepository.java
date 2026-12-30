package com.korvia.backend.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Só consultas e inserções. Não há métodos de alteração ou exclusão, de propósito.
 * Os índices da V8 atendem às duas consultas de histórico.
 */
public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {

    Page<AuditEvent> findByProjectIdOrderByOccurredAtDescSeqDesc(UUID projectId, Pageable pageable);

    Page<AuditEvent> findByEntityIdAndEntityTypeOrderByOccurredAtDescSeqDesc(UUID entityId, AuditEntityType entityType,
                                                                      Pageable pageable);
}
