package com.korvia.backend.dashboard;

import com.korvia.backend.task.Task;
import com.korvia.backend.task.TaskPriority;
import com.korvia.backend.task.TaskStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Consultas agregadas do dashboard. Todas usam o mesmo escopo:
 * - projetos ativos apenas (projetos arquivados ficam fora de todos os indicadores);
 * - tarefas não arquivadas;
 * - ADMIN vê tudo; os demais, só projetos em que são membros;
 * - :projectId opcional, para filtrar por um projeto.
 */
public interface DashboardRepository extends Repository<Task, UUID> {

    @Query("""
            select count(p) from Project p
            where p.status = com.korvia.backend.project.ProjectStatus.ACTIVE
              and (:admin = true or p.id in (select m.project.id from ProjectMember m where m.user.id = :userId))
              and (:projectId is null or p.id = :projectId)
            """)
    long countActiveProjects(@Param("admin") boolean admin, @Param("userId") UUID userId,
                             @Param("projectId") UUID projectId);

    @Query("""
            select t.status as status, count(t) as total from Task t
            where t.archivedAt is null
              and t.project.status = com.korvia.backend.project.ProjectStatus.ACTIVE
              and (:admin = true or t.project.id in (select m.project.id from ProjectMember m where m.user.id = :userId))
              and (:projectId is null or t.project.id = :projectId)
            group by t.status
            """)
    List<StatusCount> countByStatus(@Param("admin") boolean admin, @Param("userId") UUID userId,
                                    @Param("projectId") UUID projectId);

    /** Em aberto (não concluída) e com prazo anterior a hoje. */
    @Query("""
            select count(t) from Task t
            where t.archivedAt is null
              and t.project.status = com.korvia.backend.project.ProjectStatus.ACTIVE
              and t.status <> com.korvia.backend.task.TaskStatus.DONE
              and t.dueDate < :today
              and (:admin = true or t.project.id in (select m.project.id from ProjectMember m where m.user.id = :userId))
              and (:projectId is null or t.project.id = :projectId)
            """)
    long countOverdue(@Param("admin") boolean admin, @Param("userId") UUID userId,
                      @Param("projectId") UUID projectId, @Param("today") LocalDate today);

    /** Concluídas com data de conclusão dentro do intervalo [from, to). */
    @Query("""
            select count(t) from Task t
            where t.archivedAt is null
              and t.project.status = com.korvia.backend.project.ProjectStatus.ACTIVE
              and t.status = com.korvia.backend.task.TaskStatus.DONE
              and t.completedAt >= :from and t.completedAt < :to
              and (:admin = true or t.project.id in (select m.project.id from ProjectMember m where m.user.id = :userId))
              and (:projectId is null or t.project.id = :projectId)
            """)
    long countCompletedBetween(@Param("admin") boolean admin, @Param("userId") UUID userId,
                               @Param("projectId") UUID projectId,
                               @Param("from") Instant from, @Param("to") Instant to);

    /** Tarefas em aberto, por prioridade. */
    @Query("""
            select t.priority as priority, count(t) as total from Task t
            where t.archivedAt is null
              and t.project.status = com.korvia.backend.project.ProjectStatus.ACTIVE
              and t.status <> com.korvia.backend.task.TaskStatus.DONE
              and (:admin = true or t.project.id in (select m.project.id from ProjectMember m where m.user.id = :userId))
              and (:projectId is null or t.project.id = :projectId)
            group by t.priority
            """)
    List<PriorityCount> countOpenByPriority(@Param("admin") boolean admin, @Param("userId") UUID userId,
                                            @Param("projectId") UUID projectId);

    /** Projeção: total por status. */
    interface StatusCount {
        TaskStatus getStatus();

        long getTotal();
    }

    /** Projeção: total por prioridade. */
    interface PriorityCount {
        TaskPriority getPriority();

        long getTotal();
    }
}
