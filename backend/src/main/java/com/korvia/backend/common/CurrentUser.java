package com.korvia.backend.common;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/**
 * Identidade de quem faz a requisição, extraída do JWT.
 * Os services recebem este objeto, e não o Jwt do Spring, para ficarem independentes do framework de segurança.
 */
public record CurrentUser(UUID id, boolean admin) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(UUID.fromString(jwt.getSubject()), "ADMIN".equals(jwt.getClaimAsString("role")));
    }
}
