package com.korvia.backend.project;

import com.korvia.backend.common.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Regras de acesso a projetos, em um único lugar.
 *
 * - Sem vínculo com o projeto (e não ADMIN): o projeto "não existe" (404).
 * - ADMIN age com papel OWNER em qualquer projeto.
 * - Papel insuficiente para a ação: 403.
 */
@Component
public class ProjectAccess {

    private final ProjectMemberRepository members;

    public ProjectAccess(ProjectMemberRepository members) {
        this.members = members;
    }

    /** Papel efetivo do usuário no projeto. Lança 404 se ele não tem acesso. */
    public ProjectRole effectiveRole(UUID projectId, CurrentUser actor) {
        if (actor.admin()) {
            return ProjectRole.OWNER;
        }
        return members.findByProjectIdAndUserId(projectId, actor.id())
                .map(ProjectMember::getRole)
                .orElseThrow(ProjectNotFoundException::new);
    }

    /** Exige que o usuário possa gerenciar o projeto (OWNER ou MANAGER). Senão, 403. */
    public ProjectRole requireManager(UUID projectId, CurrentUser actor) {
        ProjectRole role = effectiveRole(projectId, actor);
        if (role != ProjectRole.OWNER && role != ProjectRole.MANAGER) {
            throw new AccessDeniedException("Apenas responsáveis e gerentes podem alterar o projeto.");
        }
        return role;
    }

    /** Exige que o usuário seja OWNER (ou ADMIN). Usado para conceder ou remover responsáveis. */
    public void requireOwner(UUID projectId, CurrentUser actor) {
        if (effectiveRole(projectId, actor) != ProjectRole.OWNER) {
            throw new AccessDeniedException("Apenas o responsável do projeto pode fazer esta ação.");
        }
    }
}
