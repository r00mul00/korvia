package com.korvia.backend.auth;

/** Refresh token inexistente, expirado, revogado ou já usado. A mensagem é sempre a mesma, por segurança. */
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("Sessão inválida ou expirada. Faça login novamente.");
    }
}
