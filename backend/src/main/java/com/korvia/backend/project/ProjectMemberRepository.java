package com.korvia.backend.project;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {

    /** Usado na checagem de acesso: o usuário participa deste projeto? */
    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    List<ProjectMember> findAllByProjectId(UUID projectId);

    /** Quantos responsáveis (OWNER) o projeto tem. Deve ser sempre pelo menos 1. */
    long countByProjectIdAndRole(UUID projectId, ProjectRole role);
}
