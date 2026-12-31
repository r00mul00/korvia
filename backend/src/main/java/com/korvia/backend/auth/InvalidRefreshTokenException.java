package com.korvia.backend.auth;

public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("Sessão inválida ou expirada. Faça login novamente.");
    }
}
