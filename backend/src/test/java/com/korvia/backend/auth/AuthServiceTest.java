package com.korvia.backend.auth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.korvia.backend.auth.dto.LoginRequest;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserRepository;
import com.korvia.backend.user.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

/**
 * Testes unitários das regras do AuthService, com dependências simuladas.
 * Cobrem os caminhos de falha, que são os que mais importam para a segurança.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, refreshTokenRepository, passwordEncoder, tokenService);
    }

    @Test
    void loginWithUnknownEmailIsRejected() {
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ninguem@korvia.test", "qualquer")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginWithWrongPasswordIsRejected() {
        User user = new User("ana@korvia.test", "hash", "Ana", UserRole.USER);
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@korvia.test", "errada")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginOfInactiveUserIsRejectedEvenWithCorrectPassword() {
        User user = new User("inativo@korvia.test", "hash", "Inativo", UserRole.USER);
        user.deactivate();
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(any(), any())).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("inativo@korvia.test", "certa")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void refreshWithUnknownTokenIsRejected() {
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh("token-desconhecido"))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void reuseOfRevokedTokenRevokesAllUserSessions() {
        User user = new User("reuso@korvia.test", "hash", "Reuso", UserRole.USER);
        RefreshToken revoked = new RefreshToken(user, "hash-antigo", Instant.now().plusSeconds(3600));
        revoked.revokeAt(Instant.now());
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> authService.refresh("token-antigo"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verify(refreshTokenRepository).revokeAllActiveForUser(any(), any());
    }

    @Test
    void expiredTokenIsRejectedWithoutRotation() {
        User user = new User("expirado@korvia.test", "hash", "Expirado", UserRole.USER);
        RefreshToken expired = new RefreshToken(user, "hash", Instant.now().minusSeconds(1));
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> authService.refresh("token-expirado"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verify(refreshTokenRepository, never()).revokeIfActive(any(), any());
    }

    @Test
    void losingTheRaceOnRotationIsRejected() {
        User user = new User("corrida@korvia.test", "hash", "Corrida", UserRole.USER);
        RefreshToken active = new RefreshToken(user, "hash", Instant.now().plusSeconds(3600));
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(active));
        // Outra requisição revogou o token primeiro: nenhuma linha foi alterada.
        when(refreshTokenRepository.revokeIfActive(any(), any())).thenReturn(0);

        assertThatThrownBy(() -> authService.refresh("token-corrida"))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void logoutOfUnknownTokenDoesNothing() {
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        authService.logout("token-desconhecido");

        verify(refreshTokenRepository, never()).revokeIfActive(any(), any());
    }
}
