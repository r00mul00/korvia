package com.korvia.backend.dashboard;

import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.common.ValidationRuleException;
import com.korvia.backend.dashboard.dto.DashboardResponse;
import com.korvia.backend.project.ProjectAccess;
import com.korvia.backend.project.ProjectNotFoundException;
import com.korvia.backend.project.ProjectRepository;
import com.korvia.backend.task.TaskPriority;
import com.korvia.backend.task.TaskStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * Regras do dashboard.
 *
 * Período padrão: últimos 30 dias, incluindo hoje. Máximo: 366 dias.
 * Datas são interpretadas no fuso do servidor (mesma regra do alerta de prazo).
 */
@Service
public class DashboardService {

    static final int DEFAULT_PERIOD_DAYS = 30;
    static final long MAX_PERIOD_DAYS = 365;

    private final DashboardRepository dashboard;
    private final ProjectRepository projects;
    private final ProjectAccess access;

    public DashboardService(DashboardRepository dashboard, ProjectRepository projects, ProjectAccess access) {
        this.dashboard = dashboard;
        this.projects = projects;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public DashboardResponse summary(CurrentUser actor, UUID projectId, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now();
        LocalDate end = to == null ? today : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_PERIOD_DAYS - 1L) : from;
        validatePeriod(start, end);

        // Filtro por projeto exige acesso; sem vínculo, 404, como nas demais consultas.
        if (projectId != null) {
            projects.findById(projectId).orElseThrow(ProjectNotFoundException::new);
            access.effectiveRole(projectId, actor);
        }

        boolean admin = actor.admin();
        UUID userId = actor.id();
        Instant periodStart = start.atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant periodEnd = end.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();

        return new DashboardResponse(
                start,
                end,
                dashboard.countActiveProjects(admin, userId, projectId),
                statusMap(dashboard.countByStatus(admin, userId, projectId)),
                dashboard.countOverdue(admin, userId, projectId, today),
                dashboard.countCompletedBetween(admin, userId, projectId, periodStart, periodEnd),
                priorityMap(dashboard.countOpenByPriority(admin, userId, projectId)));
    }

    static void validatePeriod(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) {
            throw new ValidationRuleException("A data inicial não pode ser posterior à data final.");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_PERIOD_DAYS) {
            throw new ValidationRuleException("O período pode ter no máximo 366 dias.");
        }
    }

    /** Preenche todas as colunas com zero, na ordem do fluxo. */
    private static Map<TaskStatus, Long> statusMap(java.util.List<DashboardRepository.StatusCount> rows) {
        Map<TaskStatus, Long> result = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) {
            result.put(status, 0L);
        }
        for (DashboardRepository.StatusCount row : rows) {
            result.put(row.getStatus(), row.getTotal());
        }
        return result;
    }

    private static Map<TaskPriority, Long> priorityMap(java.util.List<DashboardRepository.PriorityCount> rows) {
        Map<TaskPriority, Long> result = new EnumMap<>(TaskPriority.class);
        for (TaskPriority priority : TaskPriority.values()) {
            result.put(priority, 0L);
        }
        for (DashboardRepository.PriorityCount row : rows) {
            result.put(row.getPriority(), row.getTotal());
        }
        return result;
    }
}
