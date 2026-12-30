package com.korvia.backend.comment;

import com.korvia.backend.comment.dto.CommentResponse;
import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.notification.NotificationService;
import com.korvia.backend.project.ProjectAccess;
import com.korvia.backend.project.ProjectRole;
import com.korvia.backend.task.Task;
import com.korvia.backend.task.TaskService;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserNotFoundException;
import com.korvia.backend.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Regras de comentários.
 *
 * - Ler e comentar: qualquer um que tenha acesso à tarefa (membro ou ADMIN).
 * - Editar: somente o autor, e só enquanto a tarefa e o projeto estiverem ativos.
 * - Excluir: o autor, ou um gerente/responsável do projeto. Também exige tarefa e projeto ativos.
 *
 * O acesso à tarefa vem do TaskService, para a regra de 404 ficar em um só lugar.
 */
@Service
public class CommentService {

    private final TaskCommentRepository comments;
    private final UserRepository users;
    private final TaskService tasks;
    private final ProjectAccess access;
    private final NotificationService notifications;

    public CommentService(TaskCommentRepository comments, UserRepository users,
                          TaskService tasks, ProjectAccess access, NotificationService notifications) {
        this.comments = comments;
        this.users = users;
        this.tasks = tasks;
        this.access = access;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public Page<CommentResponse> list(CurrentUser actor, UUID taskId, Pageable pageable) {
        tasks.findAccessible(actor, taskId);
        return comments.findByTaskId(taskId, pageable).map(CommentResponse::from);
    }

    @Transactional
    public CommentResponse create(CurrentUser actor, UUID taskId, String body) {
        Task task = tasks.findAccessible(actor, taskId);
        TaskService.requireEditable(task);

        User author = users.findById(actor.id()).orElseThrow(UserNotFoundException::new);
        TaskComment comment = comments.saveAndFlush(new TaskComment(task, author, body));
        notifications.commentAdded(comment);
        return CommentResponse.from(comment);
    }

    @Transactional
    public CommentResponse edit(CurrentUser actor, UUID commentId, String body) {
        TaskComment comment = loadAccessible(commentId, actor);
        if (!comment.getAuthor().getId().equals(actor.id())) {
            throw new AccessDeniedException("Apenas o autor pode editar o comentário.");
        }
        TaskService.requireEditable(comment.getTask());

        comment.edit(body);
        comments.flush(); // grava já, para updatedAt entrar na resposta
        return CommentResponse.from(comment);
    }

    @Transactional
    public void delete(CurrentUser actor, UUID commentId) {
        TaskComment comment = loadAccessible(commentId, actor);
        ProjectRole role = access.effectiveRole(comment.getTask().getProject().getId(), actor);
        boolean isAuthor = comment.getAuthor().getId().equals(actor.id());
        boolean canManage = role == ProjectRole.OWNER || role == ProjectRole.MANAGER;
        if (!isAuthor && !canManage) {
            throw new AccessDeniedException("Apenas o autor do comentário ou um gerente do projeto pode excluí-lo.");
        }
        TaskService.requireEditable(comment.getTask());

        comments.delete(comment);
    }

    /** Comentário inexistente ou de tarefa sem acesso do usuário: 404 nos dois casos. */
    private TaskComment loadAccessible(UUID commentId, CurrentUser actor) {
        TaskComment comment = comments.findById(commentId).orElseThrow(CommentNotFoundException::new);
        tasks.findAccessible(actor, comment.getTask().getId());
        return comment;
    }
}
