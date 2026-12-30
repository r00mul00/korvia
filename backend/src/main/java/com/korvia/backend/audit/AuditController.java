package com.korvia.backend.audit;

import com.korvia.backend.audit.dto.AuditEventResponse;
import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.common.ValidationRuleException;
import com.korvia.backend.project.ProjectAccess;
import com.korvia.backend.project.ProjectNotFoundException;
import com.korvia.backend.project.ProjectRepository;
import com.korvia.backend.task.TaskService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Histórico (somente leitura). Quem não tem acesso ao projeto ou à tarefa recebe 404,
 * como nas demais consultas. A ordenação é fixa: do mais recente para o mais antigo.
 */
@RestController
public class AuditController {

    private final AuditService audit;
    private final ProjectRepository projects;
    private final ProjectAccess access;
    private final TaskService tasks;

    public AuditController(AuditService audit, ProjectRepository projects, ProjectAccess access, TaskService tasks) {
        this.audit = audit;
        this.projects = projects;
        this.access = access;
        this.tasks = tasks;
    }

    @GetMapping("/api/projects/{projectId}/history")
    public Page<AuditEventResponse> projectHistory(@AuthenticationPrincipal Jwt jwt,
                                                   @PathVariable UUID projectId,
                                                   @PageableDefault(size = 20) Pageable pageable) {
        CurrentUser actor = CurrentUser.from(jwt);
        validateSort(pageable.getSort());
        projects.findById(projectId).orElseThrow(ProjectNotFoundException::new);
        access.effectiveRole(projectId, actor);
        return audit.forProject(projectId, pageable);
    }

    @GetMapping("/api/tasks/{taskId}/history")
    public Page<AuditEventResponse> taskHistory(@AuthenticationPrincipal Jwt jwt,
                                                @PathVariable UUID taskId,
                                                @PageableDefault(size = 20) Pageable pageable) {
        CurrentUser actor = CurrentUser.from(jwt);
        validateSort(pageable.getSort());
        tasks.findAccessible(actor, taskId);
        return audit.forTask(taskId, pageable);
    }

    /** Ordenação fixa por data: qualquer outro campo recebe 400. */
    private static void validateSort(Sort sort) {
        for (Sort.Order order : sort) {
            if (!"occurredAt".equals(order.getProperty())) {
                throw new ValidationRuleException("Campo de ordenação inválido.");
            }
        }
    }
}
