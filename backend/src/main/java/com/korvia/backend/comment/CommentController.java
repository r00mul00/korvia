package com.korvia.backend.comment;

import com.korvia.backend.comment.dto.CommentRequest;
import com.korvia.backend.comment.dto.CommentResponse;
import com.korvia.backend.common.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Comentários de tarefas. Regras no CommentService; acesso à tarefa no TaskService. */
@RestController
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    /** Comentários da tarefa, do mais antigo para o mais novo, paginados. */
    @GetMapping("/api/tasks/{taskId}/comments")
    public Page<CommentResponse> list(@AuthenticationPrincipal Jwt jwt,
                                      @PathVariable UUID taskId,
                                      @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.ASC)
                                      Pageable pageable) {
        return commentService.list(CurrentUser.from(jwt), taskId, pageable);
    }

    @PostMapping("/api/tasks/{taskId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse create(@AuthenticationPrincipal Jwt jwt,
                                  @PathVariable UUID taskId,
                                  @Valid @RequestBody CommentRequest request) {
        return commentService.create(CurrentUser.from(jwt), taskId, request.body());
    }

    @PutMapping("/api/comments/{commentId}")
    public CommentResponse edit(@AuthenticationPrincipal Jwt jwt,
                                @PathVariable UUID commentId,
                                @Valid @RequestBody CommentRequest request) {
        return commentService.edit(CurrentUser.from(jwt), commentId, request.body());
    }

    @DeleteMapping("/api/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID commentId) {
        commentService.delete(CurrentUser.from(jwt), commentId);
    }
}
