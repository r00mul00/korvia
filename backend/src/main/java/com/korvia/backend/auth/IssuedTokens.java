package com.korvia.backend.auth;

record IssuedTokens(String accessToken, String refreshToken, long expiresInSeconds) {
}
