package com.korvia.backend.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Persistência de usuários. Regras de negócio ficam nos Services (próximas etapas). */
public interface UserRepository extends JpaRepository<User, UUID> {

    /** Busca pelo e-mail já normalizado em minúsculas. */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
