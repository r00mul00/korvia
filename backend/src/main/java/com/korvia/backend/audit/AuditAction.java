package com.korvia.backend.audit;

/** Ações registradas. Cada valor precisa estar também no CHECK da migration V8. */
public enum AuditAction {
    PROJECT_CREATED,
    PROJECT_UPDATED,
    PROJECT_ARCHIVED,
    TASK_CREATED,
    TASK_UPDATED,
    TASK_STATUS_CHANGED,
    TASK_ASSIGNEE_CHANGED,
    TASK_ARCHIVED
}
