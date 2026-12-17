package com.korvia.backend.project.dto;

import com.korvia.backend.project.ProjectMember;
import com.korvia.backend.project.ProjectRole;

import java.time.Instant;
import java.util.UUID;

public record MemberResponse(
        UUID userId,
        String fullName,
        String email,
        ProjectRole role,
        Instant joinedAt) {

    public static MemberResponse from(ProjectMember member) {
        return new MemberResponse(
                member.getUser().getId(),
                member.getUser().getFullName(),
                member.getUser().getEmail(),
                member.getRole(),
                member.getJoinedAt());
    }
}
