package com.korvia.backend.task;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.korvia.backend.project.ProjectStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {

    /**
     * Tarefas abertas, não arquivadas, em projeto ativo, com responsável ativo e prazo entre as duas datas.
     * Usado pelo alerta de prazo próximo.
     */
    @Query("""
            select t from Task t
            join fetch t.assignee a
            join fetch t.project p
            where t.dueDate between :from and :to
              and t.status <> :done
              and t.archivedAt is null
              and p.status = :activeStatus
              and a.active = true
            """)
    List<Task> findDueSoon(@Param("from") LocalDate from,
                           @Param("to") LocalDate to,
                           @Param("done") TaskStatus done,
                           @Param("activeStatus") ProjectStatus activeStatus);

    List<Task> findAllByProjectIdAndStatus(UUID projectId, TaskStatus status);

    List<Task> findAllByProjectId(UUID projectId);

    /**
     * Listagem de tarefas de um projeto com filtros opcionais.
     * Status, prioridade e responsável nulos desligam o filtro correspondente.
     * titlePattern nunca é nulo: sem filtro de título, o service envia "%" (casa tudo).
     * Com filtro, o service envia o texto já escapado (% e _ viram literais) entre "%".
     */
    @Query(value = """
            select t from Task t
            where t.project.id = :projectId
              and (:status is null or t.status = :status)
              and (:priority is null or t.priority = :priority)
              and (:assigneeId is null or t.assignee.id = :assigneeId)
              and lower(t.title) like lower(:titlePattern) escape '!'
              and (:includeArchived = true or t.archivedAt is null)
            """,
            countQuery = """
            select count(t) from Task t
            where t.project.id = :projectId
              and (:status is null or t.status = :status)
              and (:priority is null or t.priority = :priority)
              and (:assigneeId is null or t.assignee.id = :assigneeId)
              and lower(t.title) like lower(:titlePattern) escape '!'
              and (:includeArchived = true or t.archivedAt is null)
            """)
    Page<Task> search(@Param("projectId") UUID projectId,
                      @Param("status") TaskStatus status,
                      @Param("priority") TaskPriority priority,
                      @Param("assigneeId") UUID assigneeId,
                      @Param("titlePattern") String titlePattern,
                      @Param("includeArchived") boolean includeArchived,
                      Pageable pageable);
}
