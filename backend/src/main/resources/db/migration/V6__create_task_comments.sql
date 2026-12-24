-- V6: comentários em tarefas.
-- O corpo não pode ser vazio (só espaços também não). Edição é registrada em edited_at.

CREATE TABLE task_comments (
    id         uuid          PRIMARY KEY,
    task_id    uuid          NOT NULL,
    author_id  uuid          NOT NULL,
    body       varchar(2000) NOT NULL,
    created_at timestamptz   NOT NULL,
    updated_at timestamptz   NOT NULL,
    edited_at  timestamptz,

    CONSTRAINT fk_task_comments_task FOREIGN KEY (task_id) REFERENCES tasks (id),
    CONSTRAINT fk_task_comments_author FOREIGN KEY (author_id) REFERENCES users (id),
    CONSTRAINT ck_task_comments_body CHECK (length(btrim(body)) > 0),
    CONSTRAINT ck_task_comments_edited CHECK (edited_at IS NULL OR edited_at >= created_at)
);

-- Listagem da tarefa em ordem cronológica.
CREATE INDEX idx_task_comments_task_created ON task_comments (task_id, created_at);
