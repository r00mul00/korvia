package com.korvia.backend.auth.dto;

/**
 * Resposta de login e renovação. Contém só o access token.
 * O refresh token NÃO vai aqui: ele é enviado pelo servidor em cookie HttpOnly (decisão D29).
 */
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds) {

    public static TokenResponse bearer(String accessToken, long expiresInSeconds) {
        return new TokenResponse(accessToken, "Bearer", expiresInSeconds);
    }
}
