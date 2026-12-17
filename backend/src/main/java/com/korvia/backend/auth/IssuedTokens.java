package com.korvia.backend.auth;

/**
 * Par de tokens produzido pelo AuthService. Só o controller conhece a forma HTTP:
 * o refresh token vai para o cookie, e o access token vai para o corpo da resposta.
 */
record IssuedTokens(String accessToken, String refreshToken, long expiresInSeconds) {
}
