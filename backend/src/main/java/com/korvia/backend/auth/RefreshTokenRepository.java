package com.korvia.backend.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Revoga o token somente se ele ainda estiver ativo. Retorna quantas linhas mudaram.
     *
     * Por que isso é atômico: duas requisições com o mesmo token não conseguem ambas revogá-lo.
     * Só a primeira recebe 1; a segunda recebe 0 e é recusada.
     */
    // clearAutomatically: UPDATE em massa não atualiza entidades já carregadas. Limpar o contexto evita ler revogação desatualizada.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now where t.id = :id and t.revokedAt is null")
    int revokeIfActive(@Param("id") UUID id, @Param("now") Instant now);

    /** Revoga todos os tokens ativos de um usuário (usado quando há reuso suspeito). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now where t.user.id = :userId and t.revokedAt is null")
    int revokeAllActiveForUser(@Param("userId") UUID userId, @Param("now") Instant now);
}
