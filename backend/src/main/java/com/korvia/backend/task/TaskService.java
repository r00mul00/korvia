package com.korvia.backend.task;

import com.korvia.backend.audit.AuditAction;
import com.korvia.backend.audit.AuditEntityType;
import com.korvia.backend.audit.AuditService;
import com.korvia.backend.common.ConflictException;
import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.common.ValidationRuleException;
import com.korvia.backend.notification.NotificationService;
import com.korvia.backend.project.Project;
import com.korvia.backend.project.ProjectAccess;
import com.korvia.backend.project.ProjectMemberRepository;
import com.korvia.backend.project.ProjectNotFoundException;
import com.korvia.backend.project.ProjectRepository;
import com.korvia.backend.project.ProjectRole;
import com.korvia.backend.task.dto.CreateTaskRequest;
import com.korvia.backend.task.dto.TaskResponse;
import com.korvia.backend.task.dto.UpdateTaskRequest;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserNotFoundException;
import com.korvia.backend.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Regras de tarefas: criação, consulta, edição, status, responsável e arquivamento.
 *
 * Todo método passa primeiro pelo controle de acesso ao projeto (ProjectAccess),
 * e depois pelas regras de estado (projeto ou tarefa arquivados, transições, membros).
 */
@Service
public class TaskService {

    /** Lista branca de ordenação. Prioridade e status não entram: a ordem alfabética não reflete o fluxo. */
    private static final Set<String> SORTABLE_FIELDS = Set.of("title", "dueDate", "createdAt", "updatedAt");

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final TaskRepository tasks;
    private final UserRepository users;
    private final ProjectAccess access;
    private final NotificationService notifications;
    private final AuditService audit;

    public TaskService(ProjectRepository projects, ProjectMemberRepository members, TaskRepository tasks,
                       UserRepository users, ProjectAccess access, NotificationService notifications,
                       AuditService audit) {
        this.projects = projects;
        this.members = members;
        this.tasks = tasks;
        this.users = users;
        this.access = access;
        this.notifications = notifications;
        this.audit = audit;
    }

    /** Qualquer membro pode criar tarefas. O projeto precisa estar ativo. */
    @Transactional
    public TaskResponse create(CurrentUser actor, UUID projectId, CreateTaskRequest request) {
        Project project = projects.findById(projectId).orElseThrow(ProjectNotFoundException::new);
        access.effectiveRole(projectId, actor);
        requireProjectActive(project);

        User creator = users.findById(actor.id()).orElseThrow(UserNotFoundException::new);
        Task task = tasks.save(new Task(project, request.title(), request.description(), creator,
                request.priority(), request.dueDate()));
        if (request.assigneeId() != null) {
            task.assignTo(resolveAssignee(projectId, request.assigneeId()));
        }
        tasks.flush();
        audit.record(actor.id(), project, AuditEntityType.TASK, task.getId(),
                AuditAction.TASK_CREATED, "Tarefa criada.");
        notifications.taskAssigned(task, actor.id());
        return TaskResponse.from(task, today());
    }

    /**
     * Listagem paginada e filtrada. Tarefas arquivadas ficam de fora, a menos que includeArchived seja true.
     * O título é pesquisado como texto literal: % e _ digitados pelo usuário não viram curinga.
     */
    @Transactional(readOnly = true)
    public Page<TaskResponse> search(CurrentUser actor, UUID projectId, TaskFilter filter, Pageable pageable) {
        validateSort(pageable.getSort());
        projects.findById(projectId).orElseThrow(ProjectNotFoundException::new);
        access.effectiveRole(projectId, actor);

        String titlePattern = filter.title() == null || filter.title().isBlank()
                ? "%"
                : "%" + escapeLike(filter.title().trim()) + "%";
        LocalDate today = today();
        return tasks.search(projectId, filter.status(), filter.priority(), filter.assigneeId(),
                        titlePattern, filter.includeArchived(), pageable)
                .map(task -> TaskResponse.from(task, today));
    }

    @Transactional(readOnly = true)
    public TaskResponse get(CurrentUser actor, UUID taskId) {
        Task task = loadAccessible(taskId, actor);
        return TaskResponse.from(task, today());
    }

    /** Edita título, descrição, prioridade e prazo. Não altera status nem responsável. */
    @Transactional
    public TaskResponse update(CurrentUser actor, UUID taskId, UpdateTaskRequest request) {
        Task task = loadAccessible(taskId, actor);
        requireEditable(task);

        String oldTitle = task.getTitle();
        String oldDescription = task.getDescription();
        TaskPriority oldPriority = task.getPriority();
        LocalDate oldDue = task.getDueDate();

        task.updateDetails(request.title(), request.description(), request.priority(), request.dueDate());
        tasks.flush(); // grava já, para @Version e updatedAt entrarem na resposta

        List<String> changed = new ArrayList<>();
        if (!Objects.equals(oldTitle, task.getTitle())) changed.add("título");
        // A descrição é campo livre: o histórico registra que mudou, sem copiar o texto.
        if (!Objects.equals(oldDescription, task.getDescription())) changed.add("descrição");
        if (oldPriority != task.getPriority()) changed.add("prioridade");
        if (!Objects.equals(oldDue, task.getDueDate())) changed.add("prazo");
        if (!changed.isEmpty()) {
            audit.record(actor.id(), task.getProject(), AuditEntityType.TASK, taskId,
                    AuditAction.TASK_UPDATED, "Campos alterados: " + String.join(", ", changed) + ".");
        }
        return TaskResponse.from(task, today());
    }

    /** Move a tarefa no Kanban. A transição é validada pela entidade (TaskStatus). */
    @Transactional
    public TaskResponse changeStatus(CurrentUser actor, UUID taskId, TaskStatus status) {
        Task task = loadAccessible(taskId, actor);
        requireEditable(task);
        TaskStatus previous = task.getStatus();
        task.changeStatus(status);
        tasks.flush();
        if (previous != task.getStatus()) {
            audit.record(actor.id(), task.getProject(), AuditEntityType.TASK, taskId,
                    AuditAction.TASK_STATUS_CHANGED, "Status: " + previous + " → " + task.getStatus() + ".");
        }
        return TaskResponse.from(task, today());
    }

    /** Define ou remove o responsável. Quem recebe a tarefa precisa ser membro do projeto. */
    @Transactional
    public TaskResponse assign(CurrentUser actor, UUID taskId, UUID assigneeId) {
        Task task = loadAccessible(taskId, actor);
        requireEditable(task);
        UUID previousAssigneeId = task.getAssignee() == null ? null : task.getAssignee().getId();
        if (assigneeId == null) {
            task.assignTo(null);
        } else {
            task.assignTo(resolveAssignee(task.getProject().getId(), assigneeId));
        }
        tasks.flush();
        // Avisa só quando o responsável realmente mudou (reenviar o mesmo valor não gera aviso).
        if (!Objects.equals(previousAssigneeId, assigneeId)) {
            audit.record(actor.id(), task.getProject(), AuditEntityType.TASK, taskId,
                    AuditAction.TASK_ASSIGNEE_CHANGED, "Responsável alterado.");
            notifications.taskAssigned(task, actor.id());
        }
        return TaskResponse.from(task, today());
    }

    /**
     * Arquiva a tarefa. Permitido ao criador da tarefa e aos responsáveis/gerentes do projeto.
     * Idempotente: arquivar de novo não faz nada.
     */
    @Transactional
    public void archive(CurrentUser actor, UUID taskId) {
        Task task = loadAccessible(taskId, actor);
        ProjectRole role = access.effectiveRole(task.getProject().getId(), actor);
        boolean isCreator = task.getCreator().getId().equals(actor.id());
        boolean canManage = role == ProjectRole.OWNER || role == ProjectRole.MANAGER;
        if (!isCreator && !canManage) {
            throw new AccessDeniedException("Apenas o criador da tarefa ou um gerente do projeto pode arquivá-la.");
        }
        if (!task.isArchived()) {
            task.archive();
            audit.record(actor.id(), task.getProject(), AuditEntityType.TASK, taskId,
                    AuditAction.TASK_ARCHIVED, "Tarefa arquivada.");
        }
    }

    /**
     * Tarefa acessível ao usuário, para outros módulos (ex.: comentários) reaproveitarem a mesma regra.
     * Sem vínculo com o projeto, lança 404.
     */
    @Transactional(readOnly = true)
    public Task findAccessible(CurrentUser actor, UUID taskId) {
        return loadAccessible(taskId, actor);
    }

    // ---------- regras internas ----------

    private Task loadAccessible(UUID taskId, CurrentUser actor) {
        Task task = tasks.findById(taskId).orElseThrow(TaskNotFoundException::new);
        // Sem vínculo com o projeto, a tarefa "não existe" para o usuário.
        try {
            access.effectiveRole(task.getProject().getId(), actor);
        } catch (ProjectNotFoundException e) {
            throw new TaskNotFoundException();
        }
        return task;
    }

    private User resolveAssignee(UUID projectId, UUID assigneeId) {
        User assignee = users.findById(assigneeId).orElseThrow(UserNotFoundException::new);
        if (!members.existsByProjectIdAndUserId(projectId, assigneeId)) {
            throw new ValidationRuleException("O responsável precisa ser membro do projeto.");
        }
        if (!assignee.isActive()) {
            throw new ValidationRuleException("Contas desativadas não podem receber tarefas.");
        }
        return assignee;
    }

    /** Tarefa e projeto precisam estar ativos para qualquer alteração. */
    public static void requireEditable(Task task) {
        if (task.isArchived()) {
            throw new ConflictException("Tarefa arquivada não pode ser alterada.");
        }
        requireProjectActive(task.getProject());
    }

    private static void requireProjectActive(Project project) {
        if (project.isArchived()) {
            throw new ConflictException("Projeto arquivado não aceita alterações em tarefas.");
        }
    }

    private static void validateSort(Sort sort) {
        for (Sort.Order order : sort) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new ValidationRuleException("Campo de ordenação inválido.");
            }
        }
    }

    /** Escapa os caracteres especiais do LIKE, usando '!' como caractere de escape. */
    static String escapeLike(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    /** Data de referência para o cálculo de "atrasada". */
    private static LocalDate today() {
        return LocalDate.now();
    }
}
