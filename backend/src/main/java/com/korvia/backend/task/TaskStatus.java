package com.korvia.backend.task;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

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
