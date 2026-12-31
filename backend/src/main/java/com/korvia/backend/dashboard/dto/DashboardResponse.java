package com.korvia.backend.dashboard.dto;

import com.korvia.backend.task.TaskPriority;
import com.korvia.backend.task.TaskStatus;

import java.time.LocalDate;
import java.util.Map;

public record DashboardResponse(
        LocalDate from,
        LocalDate to,
        long activeProjects,
        Map<TaskStatus, Long> tasksByStatus,
        long overdueTasks,
        long completedInPeriod,
        Map<TaskPriority, Long> openTasksByPriority) {
}
