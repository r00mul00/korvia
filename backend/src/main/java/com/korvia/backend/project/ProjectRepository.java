package com.korvia.backend.project;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    List<Project> findAllByStatus(ProjectStatus status);

    /** Listagem para ADMIN: todos os projetos, com filtro opcional de status. */
    @Query(value = "select p from Project p where (:status is null or p.status = :status)",
            countQuery = "select count(p) from Project p where (:status is null or p.status = :status)")
    Page<Project> findFiltered(@Param("status") ProjectStatus status, Pageable pageable);

    /** Listagem para usuário comum: só projetos em que ele é membro. */
    @Query(value = """
            select p from Project p
            where p.id in (select m.project.id from ProjectMember m where m.user.id = :userId)
              and (:status is null or p.status = :status)
            """,
            countQuery = """
            select count(p) from Project p
            where p.id in (select m.project.id from ProjectMember m where m.user.id = :userId)
              and (:status is null or p.status = :status)
            """)
    Page<Project> findVisibleTo(@Param("userId") UUID userId, @Param("status") ProjectStatus status,
                                Pageable pageable);
}
