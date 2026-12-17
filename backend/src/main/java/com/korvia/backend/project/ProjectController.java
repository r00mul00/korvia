package com.korvia.backend.project;

import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.project.dto.CreateProjectRequest;
import com.korvia.backend.project.dto.ProjectResponse;
import com.korvia.backend.project.dto.UpdateProjectRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Projetos. Regras no ProjectService; permissões no ProjectAccess. */
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse create(@AuthenticationPrincipal Jwt jwt,
                                  @Valid @RequestBody CreateProjectRequest request) {
        return projectService.create(CurrentUser.from(jwt), request);
    }

    /** Listagem paginada. Filtro opcional: ?status=ACTIVE ou ?status=ARCHIVED. */
    @GetMapping
    public Page<ProjectResponse> list(@AuthenticationPrincipal Jwt jwt,
                                      @RequestParam(required = false) ProjectStatus status,
                                      @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return projectService.list(CurrentUser.from(jwt), status, pageable);
    }

    @GetMapping("/{projectId}")
    public ProjectResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID projectId) {
        return projectService.get(CurrentUser.from(jwt), projectId);
    }

    @PutMapping("/{projectId}")
    public ProjectResponse update(@AuthenticationPrincipal Jwt jwt,
                                  @PathVariable UUID projectId,
                                  @Valid @RequestBody UpdateProjectRequest request) {
        return projectService.update(CurrentUser.from(jwt), projectId, request);
    }

    /** Arquiva o projeto. O registro não é apagado (ver ProjectService.archive). */
    @DeleteMapping("/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID projectId) {
        projectService.archive(CurrentUser.from(jwt), projectId);
    }
}
