package com.korvia.backend.notification;

import com.korvia.backend.comment.TaskComment;
import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.notification.dto.NotificationResponse;
import com.korvia.backend.project.ProjectMemberRepository;
import com.korvia.backend.project.ProjectStatus;
import com.korvia.backend.task.Task;
import com.korvia.backend.task.TaskRepository;
import com.korvia.backend.task.TaskStatus;
import com.korvia.backend.user.User;
import com.korvia.backend.common.ValidationRuleException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Regras de notificações.
 *
 * Quem recebe:
 * - Atribuição: o novo responsável, se não for quem fez a atribuição.
 * - Comentário: o responsável e o criador da tarefa, exceto o autor do comentário.
 * - Prazo próximo: o responsável de tarefas abertas com prazo hoje ou amanhã.
 *
 * Só recebe quem ainda é membro ativo do projeto. Nada é entregue a quem perdeu o vínculo.
 * Duplicidade: a chave (destinatário, dedupe_key) é única no banco, e o insert ignora repetições.
 */
@Service
public class NotificationService {

    /** Lista branca de ordenação da listagem. */
    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt");

    /** Quantos dias antes do prazo a tarefa entra no alerta. */
    static final int DUE_SOON_DAYS = 1;

    private final NotificationRepository notifications;
    private final ProjectMemberRepository members;
    private final TaskRepository tasks;

    public NotificationService(NotificationRepository notifications, ProjectMemberRepository members,
                               TaskRepository tasks) {
        this.notifications = notifications;
        this.members = members;
        this.tasks = tasks;
    }

    // ---------- geração (chamada por outros módulos) ----------

    /**
     * Avisa o novo responsável. Chamar só quando o responsável mudou, depois do flush,
     * para que a versão da tarefa identifique esta atribuição.
     */
    @Transactional
    public void taskAssigned(Task task, UUID actorId) {
        User assignee = task.getAssignee();
        if (assignee == null || assignee.getId().equals(actorId)) {
            return;
        }
        if (!isEligible(task, assignee)) {
            return;
        }
        // A versão muda a cada alteração da tarefa: cada atribuição gera uma chave nova.
        String key = "ASSIGNED:" + task.getId() + ":v" + task.getVersion();
        insertIfAbsent(assignee, NotificationType.TASK_ASSIGNED, task, actorId, key);
    }

    /** Avisa responsável e criador da tarefa, exceto o autor do comentário. */
    @Transactional
    public void commentAdded(TaskComment comment) {
        Task task = comment.getTask();
        UUID authorId = comment.getAuthor().getId();

        // Mapa por id: responsável e criador podem ser a mesma pessoa.
        Map<UUID, User> recipients = new LinkedHashMap<>();
        if (task.getAssignee() != null) {
            recipients.put(task.getAssignee().getId(), task.getAssignee());
        }
        recipients.putIfAbsent(task.getCreator().getId(), task.getCreator());

        for (User recipient : recipients.values()) {
            if (recipient.getId().equals(authorId) || !isEligible(task, recipient)) {
                continue;
            }
            insertIfAbsent(recipient, NotificationType.COMMENT_ADDED, task, authorId,
                    "COMMENT:" + comment.getId());
        }
    }

    /**
     * Alerta de prazo próximo. Chamado pelo agendador todo dia; rodar duas vezes no mesmo dia não duplica.
     * Retorna quantas notificações novas foram criadas.
     */
    @Transactional
    public int dueSoonAlerts(LocalDate today) {
        LocalDate limit = today.plusDays(DUE_SOON_DAYS);
        List<Task> due = tasks.findDueSoon(today, limit, TaskStatus.DONE, ProjectStatus.ACTIVE);
        int created = 0;
        for (Task task : due) {
            User assignee = task.getAssignee();
            if (!isEligible(task, assignee)) {
                continue;
            }
            // Chave com o id da tarefa e a data do prazo: um aviso por tarefa e por prazo.
            String key = "DUE:" + task.getId() + ":" + task.getDueDate();
            created += insertIfAbsent(assignee, NotificationType.DUE_SOON, task, null, key);
        }
        return created;
    }

    // ---------- consulta (chamada pela API) ----------

    @Transactional(readOnly = true)
    public Page<NotificationResponse> list(CurrentUser actor, boolean unreadOnly, Pageable pageable) {
        validateSort(pageable.getSort());
        Page<Notification> page = unreadOnly
                ? notifications.findByRecipientIdAndReadAtIsNull(actor.id(), pageable)
                : notifications.findByRecipientId(actor.id(), pageable);
        return page.map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(CurrentUser actor) {
        return notifications.countByRecipientIdAndReadAtIsNull(actor.id());
    }

    /** Marca como lida. Idempotente. Notificação de outro usuário responde 404. */
    @Transactional
    public NotificationResponse markRead(CurrentUser actor, UUID notificationId) {
        Notification notification = notifications.findByIdAndRecipientId(notificationId, actor.id())
                .orElseThrow(NotificationNotFoundException::new);
        notification.markRead(Instant.now());
        notifications.flush();
        return NotificationResponse.from(notification);
    }

    // ---------- regras internas ----------

    /** Destinatário ativo e ainda membro do projeto da tarefa. */
    private boolean isEligible(Task task, User recipient) {
        return recipient.isActive()
                && members.existsByProjectIdAndUserId(task.getProject().getId(), recipient.getId());
    }

    /** Retorna 1 se criou, 0 se já existia. */
    private int insertIfAbsent(User recipient, NotificationType type, Task task, UUID actorId, String key) {
        return notifications.insertIfAbsent(UUID.randomUUID(), recipient.getId(), type.name(),
                task.getId(), actorId, key, Instant.now());
    }

    private static void validateSort(Sort sort) {
        for (Sort.Order order : sort) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new ValidationRuleException("Campo de ordenação inválido.");
            }
        }
    }
}
