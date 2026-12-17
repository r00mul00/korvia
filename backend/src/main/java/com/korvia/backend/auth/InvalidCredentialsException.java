package com.korvia.backend.auth;

/**
 * E-mail inexistente, senha errada ou conta inativa.
 * Todos os casos usam a mesma mensagem, para não revelar quais e-mails estão cadastrados.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("E-mail ou senha inválidos.");
    }
}
