package com.korvia.backend.comment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TaskCommentRepository extends JpaRepository<TaskComment, UUID> {

    /** Comentários de uma tarefa. O autor vem junto, para montar a resposta sem uma consulta por linha. */
    @EntityGraph(attributePaths = "author")
    Page<TaskComment> findByTaskId(UUID taskId, Pageable pageable);
}
