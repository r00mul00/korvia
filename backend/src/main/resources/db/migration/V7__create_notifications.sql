-- V7: notificações internas.
-- Cada linha pertence a um destinatário. dedupe_key evita a mesma notificação duas vezes:
-- a unicidade (recipient_id, dedupe_key) é a garantia no banco, não só na aplicação.
-- Não guarda o título da tarefa nem o texto do comentário: a tela busca isso só se o usuário ainda tiver acesso.

CREATE TABLE notifications (
    id           uuid         PRIMARY KEY,
    recipient_id uuid         NOT NULL,
    type         varchar(32)  NOT NULL,
    task_id      uuid         NOT NULL,
    actor_id     uuid,
    dedupe_key   varchar(200) NOT NULL,
    created_at   timestamptz  NOT NULL,
    read_at      timestamptz,

    CONSTRAINT fk_notifications_recipient FOREIGN KEY (recipient_id) REFERENCES users (id),
    CONSTRAINT fk_notifications_task FOREIGN KEY (task_id) REFERENCES tasks (id),
    CONSTRAINT fk_notifications_actor FOREIGN KEY (actor_id) REFERENCES users (id),
    CONSTRAINT uq_notifications_dedupe UNIQUE (recipient_id, dedupe_key),
    CONSTRAINT ck_notifications_type CHECK (type IN ('TASK_ASSIGNED', 'COMMENT_ADDED', 'DUE_SOON')),
    CONSTRAINT ck_notifications_read CHECK (read_at IS NULL OR read_at >= created_at)
);

-- Listagem do usuário, da mais nova para a mais antiga.
CREATE INDEX idx_notifications_recipient_created ON notifications (recipient_id, created_at DESC);

-- Contagem de não lidas (badge), só sobre as linhas pendentes.
CREATE INDEX idx_notifications_unread ON notifications (recipient_id) WHERE read_at IS NULL;
