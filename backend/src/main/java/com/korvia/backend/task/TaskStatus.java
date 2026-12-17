package com.korvia.backend.task;

/** Colunas do quadro Kanban, na ordem do fluxo de trabalho. As transições são validadas na Etapa 5. */
public enum TaskStatus {
    BACKLOG,
    TODO,
    IN_PROGRESS,
    IN_REVIEW,
    DONE
}
