-- V8: trilha de auditoria de projetos e tarefas.
-- Cada linha registra quem fez, quando, em qual projeto e o que mudou.
-- O resumo guarda só nomes de campos e valores de status: nunca descrições, comentários ou senhas.
-- A tabela é somente de inserção: um gatilho recusa UPDATE e DELETE, mesmo fora da aplicação.

CREATE TABLE audit_events (
    id           uuid         PRIMARY KEY,
    -- Ordem de inserção: desempata eventos com o mesmo instante (o relógio do Windows tem pouca resolução).
    seq          bigint       GENERATED ALWAYS AS IDENTITY UNIQUE,
    occurred_at  timestamptz  NOT NULL,
    actor_id     uuid         NOT NULL,
    project_id   uuid         NOT NULL,
    entity_type  varchar(16)  NOT NULL,
    entity_id    uuid         NOT NULL,
    action       varchar(32)  NOT NULL,
    summary      varchar(500) NOT NULL,

    CONSTRAINT fk_audit_events_actor FOREIGN KEY (actor_id) REFERENCES users (id),
    CONSTRAINT fk_audit_events_project FOREIGN KEY (project_id) REFERENCES projects (id),
    CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN ('PROJECT', 'TASK')),
    CONSTRAINT ck_audit_events_action CHECK (action IN (
        'PROJECT_CREATED', 'PROJECT_UPDATED', 'PROJECT_ARCHIVED',
        'TASK_CREATED', 'TASK_UPDATED', 'TASK_STATUS_CHANGED', 'TASK_ASSIGNEE_CHANGED', 'TASK_ARCHIVED'))
);

-- Histórico do projeto e da tarefa, do mais recente para o mais antigo.
CREATE INDEX idx_audit_events_project_occurred ON audit_events (project_id, occurred_at DESC, seq DESC);
CREATE INDEX idx_audit_events_entity_occurred ON audit_events (entity_id, occurred_at DESC, seq DESC);

-- Impede alteração e exclusão de registros, inclusive por SQL direto.
CREATE FUNCTION audit_events_block_changes() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Registros de auditoria não podem ser alterados nem excluídos.';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_events_immutable
    BEFORE UPDATE OR DELETE ON audit_events
    FOR EACH ROW EXECUTE FUNCTION audit_events_block_changes();
