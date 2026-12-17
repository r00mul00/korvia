package com.korvia.backend.task;

import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.task.dto.AssignTaskRequest;
import com.korvia.backend.task.dto.ChangeStatusRequest;
import com.korvia.backend.task.dto.CreateTaskRequest;
import com.korvia.backend.task.dto.TaskResponse;
import com.korvia.backend.task.dto.UpdateTaskRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Tarefas. Regras no TaskService; acesso ao projeto no ProjectAccess. */
@RestController
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping("/api/projects/{projectId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@AuthenticationPrincipal Jwt jwt,
                               @PathVariable UUID projectId,
                               @Valid @RequestBody CreateTaskRequest request) {
        return taskService.create(CurrentUser.from(jwt), projectId, request);
    }

    /**
     * Listagem do projeto com filtros, pesquisa por título, paginação e ordenação.
     * Exemplos: ?status=TODO&priority=HIGH&assigneeId=...&title=relatorio&sort=dueDate,asc
     */
    @GetMapping("/api/projects/{projectId}/tasks")
    public Page<TaskResponse> search(@AuthenticationPrincipal Jwt jwt,
                                     @PathVariable UUID projectId,
                                     @RequestParam(required = false) TaskStatus status,
                                     @RequestParam(required = false) TaskPriority priority,
                                     @RequestParam(required = false) UUID assigneeId,
                                     @RequestParam(required = false) String title,
                                     @RequestParam(defaultValue = "false") boolean includeArchived,
                                     @PageableDefault(size = 20, sort = "createdAt", direction = Direction.DESC)
                                     Pageable pageable) {
        TaskFilter filter = new TaskFilter(status, priority, assigneeId, title, includeArchived);
        return taskService.search(CurrentUser.from(jwt), projectId, filter, pageable);
    }

    @GetMapping("/api/tasks/{taskId}")
    public TaskResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID taskId) {
        return taskService.get(CurrentUser.from(jwt), taskId);
    }

    @PutMapping("/api/tasks/{taskId}")
    public TaskResponse update(@AuthenticationPrincipal Jwt jwt,
                               @PathVariable UUID taskId,
                               @Valid @RequestBody UpdateTaskRequest request) {
        return taskService.update(CurrentUser.from(jwt), taskId, request);
    }

    /** Movimentação no Kanban. Transições inválidas respondem 409. */
    @PatchMapping("/api/tasks/{taskId}/status")
    public TaskResponse changeStatus(@AuthenticationPrincipal Jwt jwt,
                                     @PathVariable UUID taskId,
                                     @Valid @RequestBody ChangeStatusRequest request) {
        return taskService.changeStatus(CurrentUser.from(jwt), taskId, request.status());
    }

    @PatchMapping("/api/tasks/{taskId}/assignee")
    public TaskResponse assign(@AuthenticationPrincipal Jwt jwt,
                               @PathVariable UUID taskId,
                               @RequestBody AssignTaskRequest request) {
        return taskService.assign(CurrentUser.from(jwt), taskId, request.assigneeId());
    }

    /** "Excluir" arquiva a tarefa. O registro e o histórico são preservados. */
    @DeleteMapping("/api/tasks/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID taskId) {
        taskService.archive(CurrentUser.from(jwt), taskId);
    }
}
