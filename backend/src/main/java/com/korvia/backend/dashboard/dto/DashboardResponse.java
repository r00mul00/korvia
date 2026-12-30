package com.korvia.backend.dashboard.dto;

import com.korvia.backend.task.TaskPriority;
import com.korvia.backend.task.TaskStatus;

import java.time.LocalDate;
import java.util.Map;

/**
 * Indicadores do dashboard.
 *
 * Os indicadores de situação (projetos ativos, por status, atrasadas, por prioridade) são o retrato de hoje.
 * Só "concluídas" depende do período: from e to dizem exatamente qual intervalo foi usado.
 * Todas as chaves de status e prioridade aparecem, mesmo com zero.
 */
public record DashboardResponse(
        LocalDate from,
        LocalDate to,
        long activeProjects,
        Map<TaskStatus, Long> tasksByStatus,
        long overdueTasks,
        long completedInPeriod,
        Map<TaskPriority, Long> openTasksByPriority) {
}
