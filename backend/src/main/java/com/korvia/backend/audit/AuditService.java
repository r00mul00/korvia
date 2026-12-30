package com.korvia.backend.audit;

import com.korvia.backend.audit.dto.AuditEventResponse;
import com.korvia.backend.project.Project;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Grava e consulta a trilha de auditoria.
 *
 * O resumo é montado por quem chama, com cuidado: só nomes de campos e valores de status,
 * prioridade e datas. Descrições, comentários e dados de conta não entram.
 * Quem consulta precisa ter acesso ao projeto; essa verificação fica no AuditController.
 */
@Service
public class AuditService {

    private final AuditEventRepository events;
    private final UserRepository users;

    public AuditService(AuditEventRepository events, UserRepository users) {
        this.events = events;
        this.users = users;
    }

    /** Grava um evento na transação atual. Deve ser chamado depois que a alteração foi aplicada. */
    @Transactional
    public void record(UUID actorId, Project project, AuditEntityType entityType, UUID entityId,
                       AuditAction action, String summary) {
        User actor = users.getReferenceById(actorId);
        events.save(new AuditEvent(actor, project, entityType, entityId, action, summary, Instant.now()));
    }

    /** Histórico do projeto inteiro, incluindo as tarefas. */
    @Transactional(readOnly = true)
    public Page<AuditEventResponse> forProject(UUID projectId, Pageable pageable) {
        return events.findByProjectIdOrderByOccurredAtDescSeqDesc(projectId, pageable).map(AuditEventResponse::from);
    }

    /** Histórico de uma tarefa específica. */
    @Transactional(readOnly = true)
    public Page<AuditEventResponse> forTask(UUID taskId, Pageable pageable) {
        return events.findByEntityIdAndEntityTypeOrderByOccurredAtDescSeqDesc(taskId, AuditEntityType.TASK, pageable)
                .map(AuditEventResponse::from);
    }
}
