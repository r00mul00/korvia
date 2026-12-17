package com.korvia.backend.web;

import java.time.Instant;
import java.util.Map;

/**
 * Formato único de erro da API. Todo erro, inclusive 401 e 403, tem esta forma.
 * fieldErrors aparece só em erros de validação (campo -> mensagem).
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors) {
}
