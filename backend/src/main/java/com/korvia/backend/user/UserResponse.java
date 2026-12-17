package com.korvia.backend.user;

import java.time.Instant;
import java.util.UUID;

/**
 * Representação pública do usuário.
 * Não inclui o hash da senha: a API nunca expõe a entidade diretamente.
 */
public record UserResponse(
        UUID id,
        String email,
        String fullName,
        UserRole role,
        boolean active,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt());
    }
}
