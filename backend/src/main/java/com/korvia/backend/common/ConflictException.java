package com.korvia.backend.common;

/** Operação impossível no estado atual do recurso (ex.: editar projeto arquivado). Resposta 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
