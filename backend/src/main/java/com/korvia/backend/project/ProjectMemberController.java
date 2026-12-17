package com.korvia.backend.project;

import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.project.dto.AddMemberRequest;
import com.korvia.backend.project.dto.MemberResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Membros de um projeto. Regras no ProjectMembershipService. */
@RestController
@RequestMapping("/api/projects/{projectId}/members")
public class ProjectMemberController {

    private final ProjectMembershipService membershipService;

    public ProjectMemberController(ProjectMembershipService membershipService) {
        this.membershipService = membershipService;
    }

    @GetMapping
    public List<MemberResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID projectId) {
        return membershipService.list(CurrentUser.from(jwt), projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse add(@AuthenticationPrincipal Jwt jwt,
                              @PathVariable UUID projectId,
                              @Valid @RequestBody AddMemberRequest request) {
        return membershipService.add(CurrentUser.from(jwt), projectId, request);
    }

    /** Remove um membro. Usado também para sair do projeto (userId = o próprio usuário). */
    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt,
                       @PathVariable UUID projectId,
                       @PathVariable UUID userId) {
        membershipService.remove(CurrentUser.from(jwt), projectId, userId);
    }
}
