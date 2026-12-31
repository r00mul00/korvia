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

@Service
public class AuditService {

    private final AuditEventRepository events;
    private final UserRepository users;

    public AuditService(AuditEventRepository events, UserRepository users) {
        this.events = events;
        this.users = users;
    }

    @Transactional
    public void record(UUID actorId, Project project, AuditEntityType entityType, UUID entityId,
                       AuditAction action, String summary) {
        User actor = users.getReferenceById(actorId);
        events.save(new AuditEvent(actor, project, entityType, entityId, action, summary, Instant.now()));
    }

    @Transactional(readOnly = true)
    public Page<AuditEventResponse> forProject(UUID projectId, Pageable pageable) {
        return events.findByProjectIdOrderByOccurredAtDescSeqDesc(projectId, pageable).map(AuditEventResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<AuditEventResponse> forTask(UUID taskId, Pageable pageable) {
        return events.findByEntityIdAndEntityTypeOrderByOccurredAtDescSeqDesc(taskId, AuditEntityType.TASK, pageable)
                .map(AuditEventResponse::from);
    }
}
