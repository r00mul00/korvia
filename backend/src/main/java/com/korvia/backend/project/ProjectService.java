package com.korvia.backend.project;

import com.korvia.backend.audit.AuditAction;
import com.korvia.backend.audit.AuditEntityType;
import com.korvia.backend.audit.AuditService;
import com.korvia.backend.common.ConflictException;
import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.common.ValidationRuleException;
import com.korvia.backend.project.dto.CreateProjectRequest;
import com.korvia.backend.project.dto.ProjectResponse;
import com.korvia.backend.project.dto.UpdateProjectRequest;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserNotFoundException;
import com.korvia.backend.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Regras de projetos: criação, consulta, edição e arquivamento.
 * Toda operação verifica acesso antes de qualquer alteração (ver ProjectAccess).
 */
@Service
public class ProjectService {

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final UserRepository users;
    private final ProjectAccess access;
    private final AuditService audit;

    public ProjectService(ProjectRepository projects, ProjectMemberRepository members,
                          UserRepository users, ProjectAccess access, AuditService audit) {
        this.projects = projects;
        this.members = members;
        this.users = users;
        this.access = access;
        this.audit = audit;
    }

    /** Quem cria o projeto vira o responsável e recebe o papel OWNER, tudo na mesma transação. */
    @Transactional
    public ProjectResponse create(CurrentUser actor, CreateProjectRequest request) {
        validateDates(request.startDate(), request.dueDate());
        User owner = users.findById(actor.id()).orElseThrow(UserNotFoundException::new);
        Project project = projects.save(new Project(
                request.name(), request.description(), owner, request.startDate(), request.dueDate()));
        members.save(new ProjectMember(project, owner, ProjectRole.OWNER));
        audit.record(actor.id(), project, AuditEntityType.PROJECT, project.getId(),
                AuditAction.PROJECT_CREATED, "Projeto criado.");
        return ProjectResponse.from(project);
    }

    /** ADMIN vê todos os projetos; os demais, só os que participam. */
    @Transactional(readOnly = true)
    public Page<ProjectResponse> list(CurrentUser actor, ProjectStatus status, Pageable pageable) {
        validateSort(pageable.getSort());
        Page<Project> page = actor.admin()
                ? projects.findFiltered(status, pageable)
                : projects.findVisibleTo(actor.id(), status, pageable);
        return page.map(ProjectResponse::from);
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(CurrentUser actor, UUID projectId) {
        Project project = load(projectId);
        access.effectiveRole(projectId, actor); // lança 404 se não houver acesso
        return ProjectResponse.from(project);
    }

    /** Edição completa. Exige OWNER ou MANAGER, e o projeto não pode estar arquivado. */
    @Transactional
    public ProjectResponse update(CurrentUser actor, UUID projectId, UpdateProjectRequest request) {
        Project project = load(projectId);
        access.requireManager(projectId, actor);
        requireNotArchived(project);
        validateDates(request.startDate(), request.dueDate());

        // Guarda os valores anteriores para registrar só o que de fato mudou.
        String oldName = project.getName();
        String oldDescription = project.getDescription();
        LocalDate oldStart = project.getStartDate();
        LocalDate oldDue = project.getDueDate();
        UUID oldOwnerId = project.getOwner().getId();

        project.updateDetails(request.name(), request.description(), request.startDate(), request.dueDate());

        if (request.ownerId() != null && !request.ownerId().equals(project.getOwner().getId())) {
            User newOwner = users.findById(request.ownerId()).orElseThrow(UserNotFoundException::new);
            // O responsável precisa fazer parte do projeto, para poder ser atribuído a tarefas depois.
            if (!members.existsByProjectIdAndUserId(projectId, newOwner.getId())) {
                throw new ValidationRuleException("O novo responsável precisa ser membro do projeto.");
            }
            project.changeOwner(newOwner);
        }
        // Grava agora: @Version e updatedAt só são atualizados no flush. Sem isso, a resposta teria dados antigos.
        projects.flush();

        List<String> changed = new ArrayList<>();
        if (!Objects.equals(oldName, project.getName())) changed.add("nome");
        // A descrição é campo livre: o histórico registra que mudou, sem copiar o texto.
        if (!Objects.equals(oldDescription, project.getDescription())) changed.add("descrição");
        if (!Objects.equals(oldStart, project.getStartDate())) changed.add("início");
        if (!Objects.equals(oldDue, project.getDueDate())) changed.add("prazo");
        if (!Objects.equals(oldOwnerId, project.getOwner().getId())) changed.add("responsável");
        if (!changed.isEmpty()) {
            audit.record(actor.id(), project, AuditEntityType.PROJECT, projectId,
                    AuditAction.PROJECT_UPDATED, "Campos alterados: " + String.join(", ", changed) + ".");
        }
        return ProjectResponse.from(project);
    }

    /**
     * "Excluir" arquiva. O registro e o histórico são preservados (status ARCHIVED).
     * Operação idempotente: arquivar um projeto já arquivado não faz nada.
     */
    @Transactional
    public void archive(CurrentUser actor, UUID projectId) {
        Project project = load(projectId);
        access.requireManager(projectId, actor);
        if (!project.isArchived()) {
            project.archive();
            audit.record(actor.id(), project, AuditEntityType.PROJECT, projectId,
                    AuditAction.PROJECT_ARCHIVED, "Projeto arquivado.");
        }
    }

    /**
     * Lista branca de campos ordenáveis. Além de evitar erro de consulta, impede ordenar por
     * campos internos (como a versão ou o hash de senha do usuário, quando existirem nas consultas).
     */
    private static final Set<String> SORTABLE_FIELDS = Set.of(
            "name", "status", "startDate", "dueDate", "createdAt", "updatedAt");

    static void validateSort(Sort sort) {
        for (Sort.Order order : sort) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new ValidationRuleException("Campo de ordenação inválido.");
            }
        }
    }

    private Project load(UUID projectId) {
        return projects.findById(projectId).orElseThrow(ProjectNotFoundException::new);
    }

    private static void requireNotArchived(Project project) {
        if (project.isArchived()) {
            throw new ConflictException("Projeto arquivado não pode ser alterado.");
        }
    }

    /** Prazo final, quando informado, não pode ser anterior à data de início. */
    static void validateDates(LocalDate startDate, LocalDate dueDate) {
        if (startDate != null && dueDate != null && dueDate.isBefore(startDate)) {
            throw new ValidationRuleException("O prazo final não pode ser anterior à data de início.");
        }
    }
}
