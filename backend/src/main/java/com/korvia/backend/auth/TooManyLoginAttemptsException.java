package com.korvia.backend.auth;

import java.time.Duration;

/** Muitas tentativas de login falhas na janela atual (decisão D65). Responde 429 com Retry-After. */
public class TooManyLoginAttemptsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyLoginAttemptsException(Duration retryAfter) {
        super("Muitas tentativas de login. Aguarde antes de tentar novamente.");
        // Arredonda para cima: informar 0 segundos faria o cliente tentar de novo antes de a janela abrir.
        this.retryAfterSeconds = Math.max(1, (retryAfter.toMillis() + 999) / 1000);
    }

    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
