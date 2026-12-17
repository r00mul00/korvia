package com.korvia.backend.task;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Colunas do quadro Kanban, na ordem do fluxo de trabalho.
 *
 * As transições permitidas ficam aqui, em um único lugar, para que a regra seja testada
 * sem banco e não possa ser contornada por um endpoint novo.
 *
 *   BACKLOG -> TODO -> IN_PROGRESS -> IN_REVIEW -> DONE
 *
 * Voltas são permitidas um passo por vez. DONE só pode ser reaberta para IN_REVIEW.
 */
public enum TaskStatus {
    BACKLOG,
    TODO,
    IN_PROGRESS,
    IN_REVIEW,
    DONE;

    private static final Map<TaskStatus, Set<TaskStatus>> ALLOWED_NEXT = new EnumMap<>(TaskStatus.class);

    static {
        ALLOWED_NEXT.put(BACKLOG, EnumSet.of(TODO));
        ALLOWED_NEXT.put(TODO, EnumSet.of(BACKLOG, IN_PROGRESS));
        ALLOWED_NEXT.put(IN_PROGRESS, EnumSet.of(TODO, IN_REVIEW));
        ALLOWED_NEXT.put(IN_REVIEW, EnumSet.of(IN_PROGRESS, DONE));
        ALLOWED_NEXT.put(DONE, EnumSet.of(IN_REVIEW));
    }

    public boolean canTransitionTo(TaskStatus next) {
        return ALLOWED_NEXT.get(this).contains(next);
    }
}
