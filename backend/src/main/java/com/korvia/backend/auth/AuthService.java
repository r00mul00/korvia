package com.korvia.backend.auth;

import com.korvia.backend.auth.dto.LoginRequest;
import com.korvia.backend.auth.dto.RegisterRequest;
import com.korvia.backend.auth.dto.TokenResponse;
import com.korvia.backend.user.EmailAlreadyRegisteredException;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserRepository;
import com.korvia.backend.user.UserResponse;
import com.korvia.backend.user.UserRole;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

/** Regras de cadastro, login, renovação e logout. */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       TokenService tokenService) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    /** Cadastro público: sempre cria conta com papel USER. Promoção a ADMIN é feita por um administrador. */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }
        User user = new User(email, passwordEncoder.encode(request.password()), request.fullName(), UserRole.USER);
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(normalizeEmail(request.email()))
                .orElseThrow(InvalidCredentialsException::new);
        // Mesma mensagem para senha errada e conta inativa: não revelar detalhes da conta.
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash()) || !user.isActive()) {
            throw new InvalidCredentialsException();
        }
        return issueTokens(user);
    }

    /**
     * Troca um refresh token válido por um novo par de tokens (rotação).
     *
     * noRollbackFor: quando detectamos reuso, revogamos todos os tokens do usuário e depois recusamos a requisição.
     * Sem essa regra, a exceção faria rollback e a revogação seria desfeita.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public TokenResponse refresh(String rawRefreshToken) {
        Instant now = Instant.now();
        RefreshToken stored = refreshTokenRepository.findByTokenHash(TokenService.sha256Hex(rawRefreshToken))
                .orElseThrow(InvalidRefreshTokenException::new);

        if (stored.isRevoked()) {
            // Token já usado ou revogado sendo apresentado de novo: possível roubo. Encerra todas as sessões do usuário.
            refreshTokenRepository.revokeAllActiveForUser(stored.getUser().getId(), now);
            throw new InvalidRefreshTokenException();
        }
        if (stored.isExpiredAt(now)) {
            throw new InvalidRefreshTokenException();
        }
        User user = stored.getUser();
        if (!user.isActive()) {
            throw new InvalidRefreshTokenException();
        }
        // Revogação atômica: se outra requisição já consumiu este token, o retorno é 0 e recusamos.
        if (refreshTokenRepository.revokeIfActive(stored.getId(), now) != 1) {
            throw new InvalidRefreshTokenException();
        }
        return issueTokens(user);
    }

    /** Logout: revoga o refresh token informado. Idempotente: token desconhecido também não gera erro. */
    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenRepository.findByTokenHash(TokenService.sha256Hex(rawRefreshToken))
                .ifPresent(token -> refreshTokenRepository.revokeIfActive(token.getId(), Instant.now()));
    }

    private TokenResponse issueTokens(User user) {
        Instant now = Instant.now();
        String rawRefreshToken = tokenService.newRefreshTokenValue();
        refreshTokenRepository.save(new RefreshToken(
                user,
                TokenService.sha256Hex(rawRefreshToken),
                now.plus(tokenService.refreshTokenLifetime())));
        String accessToken = tokenService.issueAccessToken(user, now);
        return TokenResponse.bearer(accessToken, rawRefreshToken, tokenService.accessTokenLifetimeSeconds());
    }

    /** E-mail sempre em minúsculas, com espaços removidos, antes de qualquer consulta. */
    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
