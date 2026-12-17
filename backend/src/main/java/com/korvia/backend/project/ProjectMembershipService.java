package com.korvia.backend.project;

import com.korvia.backend.common.ConflictException;
import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.common.ValidationRuleException;
import com.korvia.backend.project.dto.AddMemberRequest;
import com.korvia.backend.project.dto.MemberResponse;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserNotFoundException;
import com.korvia.backend.user.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Regras de membros de projeto.
 *
 * Invariantes protegidas aqui:
 * 1. Todo projeto tem pelo menos um OWNER.
 * 2. O responsável do projeto (owner) não pode ser removido sem antes ser substituído.
 * 3. Apenas um OWNER concede ou remove o papel OWNER.
 */
@Service
public class ProjectMembershipService {

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final UserRepository users;
    private final ProjectAccess access;

    public ProjectMembershipService(ProjectRepository projects, ProjectMemberRepository members,
                                    UserRepository users, ProjectAccess access) {
        this.projects = projects;
        this.members = members;
        this.users = users;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> list(CurrentUser actor, UUID projectId) {
        load(projectId);
        access.effectiveRole(projectId, actor); // 404 se não houver acesso
        return members.findAllByProjectId(projectId).stream().map(MemberResponse::from).toList();
    }

    @Transactional
    public MemberResponse add(CurrentUser actor, UUID projectId, AddMemberRequest request) {
        Project project = load(projectId);
        ProjectRole actorRole = access.requireManager(projectId, actor);
        requireNotArchived(project);

        if (request.role() == ProjectRole.OWNER && actorRole != ProjectRole.OWNER) {
            throw new AccessDeniedException("Apenas o responsável do projeto pode conceder o papel de responsável.");
        }

        User user = users.findById(request.userId()).orElseThrow(UserNotFoundException::new);
        if (!user.isActive()) {
            throw new ValidationRuleException("Contas desativadas não podem ser adicionadas a projetos.");
        }
        if (members.findByProjectIdAndUserId(projectId, user.getId()).isPresent()) {
            throw new ConflictException("Este usuário já é membro do projeto.");
        }

        ProjectMember saved = members.save(new ProjectMember(project, user, request.role()));
        return MemberResponse.from(saved);
    }

    /**
     * Remove um membro. Um usuário pode sair do próprio projeto (autorremoção),
     * desde que as invariantes sejam respeitadas.
     */
    @Transactional
    public void remove(CurrentUser actor, UUID projectId, UUID userId) {
        Project project = load(projectId);
        ProjectRole actorRole = access.effectiveRole(projectId, actor); // 404 se não houver acesso
        boolean leavingByItself = actor.id().equals(userId);

        if (!leavingByItself) {
            access.requireManager(projectId, actor);
        }
        requireNotArchived(project);

        ProjectMember target = members.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(ProjectMemberNotFoundException::new);

        // Só um OWNER pode remover outro OWNER.
        if (target.getRole() == ProjectRole.OWNER && actorRole != ProjectRole.OWNER) {
            throw new AccessDeniedException("Apenas o responsável do projeto pode remover outro responsável.");
        }
        // Invariante 1: o projeto nunca fica sem responsável.
        if (target.getRole() == ProjectRole.OWNER
                && members.countByProjectIdAndRole(projectId, ProjectRole.OWNER) <= 1) {
            throw new ConflictException("O projeto precisa ter pelo menos um responsável.");
        }
        // Invariante 2: o responsável do projeto não sai sem substituto.
        if (project.getOwner().getId().equals(userId)) {
            throw new ConflictException(
                    "Transfira a responsabilidade do projeto para outro membro antes de remover este usuário.");
        }
        members.delete(target);
    }

    private Project load(UUID projectId) {
        return projects.findById(projectId).orElseThrow(ProjectNotFoundException::new);
    }

    private static void requireNotArchived(Project project) {
        if (project.isArchived()) {
            throw new ConflictException("Projeto arquivado não pode ter membros alterados.");
        }
    }
}
