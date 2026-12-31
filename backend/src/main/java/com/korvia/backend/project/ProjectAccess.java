package com.korvia.backend.project;

import com.korvia.backend.common.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ProjectAccess {

    private final ProjectMemberRepository members;

    public ProjectAccess(ProjectMemberRepository members) {
        this.members = members;
    }

    public ProjectRole effectiveRole(UUID projectId, CurrentUser actor) {
        if (actor.admin()) {
            return ProjectRole.OWNER;
        }
        return members.findByProjectIdAndUserId(projectId, actor.id())
                .map(ProjectMember::getRole)
                .orElseThrow(ProjectNotFoundException::new);
    }

    public ProjectRole requireManager(UUID projectId, CurrentUser actor) {
        ProjectRole role = effectiveRole(projectId, actor);
        if (role != ProjectRole.OWNER && role != ProjectRole.MANAGER) {
            throw new AccessDeniedException("Apenas responsáveis e gerentes podem alterar o projeto.");
        }
        return role;
    }

    public void requireOwner(UUID projectId, CurrentUser actor) {
        if (effectiveRole(projectId, actor) != ProjectRole.OWNER) {
            throw new AccessDeniedException("Apenas o responsável do projeto pode fazer esta ação.");
        }
    }
}
