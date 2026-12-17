-- V3: projetos e membros de projetos.
-- Arquivamento é feito pelo status ARCHIVED (o projeto não é apagado, para preservar o histórico).

CREATE TABLE projects (
    id          uuid          PRIMARY KEY,
    name        varchar(120)  NOT NULL,
    description varchar(2000),
    status      varchar(20)   NOT NULL,
    start_date  date,
    due_date    date,
    owner_id    uuid          NOT NULL,
    created_at  timestamptz   NOT NULL,
    updated_at  timestamptz   NOT NULL,
    -- Controle otimista de concorrência (@Version no JPA).
    version     bigint        NOT NULL DEFAULT 0,

    CONSTRAINT fk_projects_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT ck_projects_status CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    CONSTRAINT ck_projects_dates CHECK (due_date IS NULL OR start_date IS NULL OR due_date >= start_date)
);

CREATE INDEX idx_projects_status ON projects (status);
CREATE INDEX idx_projects_owner ON projects (owner_id);

CREATE TABLE project_members (
    id         uuid        PRIMARY KEY,
    project_id uuid        NOT NULL,
    user_id    uuid        NOT NULL,
    role       varchar(20) NOT NULL,
    joined_at  timestamptz NOT NULL,

    -- Um usuário aparece no mesmo projeto no máximo uma vez.
    CONSTRAINT uk_project_members_project_user UNIQUE (project_id, user_id),
    CONSTRAINT fk_project_members_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_project_members_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_project_members_role CHECK (role IN ('OWNER', 'MANAGER', 'MEMBER'))
);

-- Consulta frequente: "em quais projetos este usuário participa?" (índice de user_id).
CREATE INDEX idx_project_members_user ON project_members (user_id);
