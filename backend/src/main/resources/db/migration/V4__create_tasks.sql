-- V4: tarefas.
-- Invariante garantida pelo banco: a tarefa tem data de conclusão se e somente se está DONE.

CREATE TABLE tasks (
    id           uuid          PRIMARY KEY,
    project_id   uuid          NOT NULL,
    title        varchar(200)  NOT NULL,
    description  varchar(5000),
    creator_id   uuid          NOT NULL,
    assignee_id  uuid,
    priority     varchar(20)   NOT NULL,
    status       varchar(20)   NOT NULL,
    due_date     date,
    completed_at timestamptz,
    archived_at  timestamptz,
    created_at   timestamptz   NOT NULL,
    updated_at   timestamptz   NOT NULL,
    -- Controle otimista de concorrência (@Version no JPA).
    version      bigint        NOT NULL DEFAULT 0,

    CONSTRAINT fk_tasks_project FOREIGN KEY (project_id) REFERENCES projects (id),
    CONSTRAINT fk_tasks_creator FOREIGN KEY (creator_id) REFERENCES users (id),
    CONSTRAINT fk_tasks_assignee FOREIGN KEY (assignee_id) REFERENCES users (id),
    CONSTRAINT ck_tasks_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT ck_tasks_status CHECK (status IN ('BACKLOG', 'TODO', 'IN_PROGRESS', 'IN_REVIEW', 'DONE')),
    CONSTRAINT ck_tasks_completed_consistency CHECK ((status = 'DONE') = (completed_at IS NOT NULL))
);

-- Quadro Kanban e listagens: tarefas de um projeto por status.
CREATE INDEX idx_tasks_project_status ON tasks (project_id, status);
-- "Minhas tarefas": só linhas com responsável (índice parcial, economiza espaço).
CREATE INDEX idx_tasks_assignee ON tasks (assignee_id) WHERE assignee_id IS NOT NULL;
-- Tarefas em aberto com prazo (base para o indicador de tarefas atrasadas).
CREATE INDEX idx_tasks_open_due ON tasks (project_id, due_date) WHERE completed_at IS NULL;
