package com.korvia.backend.common;

/** Regra de negócio violada pela entrada (ex.: prazo anterior ao início). Resposta 400. */
public class ValidationRuleException extends RuntimeException {

    public ValidationRuleException(String message) {
        super(message);
    }
}
