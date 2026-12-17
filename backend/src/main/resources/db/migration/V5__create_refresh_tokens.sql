-- V5: refresh tokens de autenticação.
-- Guardamos apenas o SHA-256 do token (nunca o valor em si). Quem vaza o banco não consegue usar os tokens.
-- Revogação é feita marcando revoked_at, então o histórico de uso fica preservado.

CREATE TABLE refresh_tokens (
    id          uuid         PRIMARY KEY,
    user_id     uuid         NOT NULL,
    token_hash  varchar(64)  NOT NULL,
    expires_at  timestamptz  NOT NULL,
    revoked_at  timestamptz,
    created_at  timestamptz  NOT NULL,

    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- Usado para revogar todos os tokens de um usuário (detecção de reuso).
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);
