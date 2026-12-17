package com.korvia.backend.auth;

import com.korvia.backend.config.KorviaProperties;
import com.korvia.backend.user.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Emite access tokens (JWT) e gera refresh tokens opacos.
 *
 * - Access token: JWT assinado com HMAC-SHA256, curta duração, sem consulta ao banco na validação.
 * - Refresh token: 256 bits aleatórios em Base64 URL. Só o hash SHA-256 é persistido.
 */
@Service
public class TokenService {

    /** Emissor dos JWT. A validação exige que o token traga exatamente este valor. */
    public static final String ISSUER = "korvia";

    private static final int REFRESH_TOKEN_BYTES = 32;

    private final JwtEncoder jwtEncoder;
    private final KorviaProperties.Jwt jwtProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    public TokenService(JwtEncoder jwtEncoder, KorviaProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.jwtProperties = properties.jwt();
    }

    /** Gera o JWT de acesso. O "sub" é o id do usuário; o "role" é o papel global. */
    public String issueAccessToken(User user, Instant now) {
        Instant expiresAt = now.plus(Duration.ofMinutes(jwtProperties.accessTokenMinutes()));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.getId().toString())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /** Valor do refresh token entregue ao cliente. Nunca é persistido em texto puro. */
    public String newRefreshTokenValue() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public Duration refreshTokenLifetime() {
        return Duration.ofDays(jwtProperties.refreshTokenDays());
    }

    /** Validade do access token em segundos, informada ao cliente para ele saber quando renovar. */
    public long accessTokenLifetimeSeconds() {
        return Duration.ofMinutes(jwtProperties.accessTokenMinutes()).toSeconds();
    }

    /** SHA-256 em hexadecimal (64 caracteres). Determinístico, para permitir busca por igualdade. */
    public static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 é obrigatório em toda JVM; se faltar, o ambiente está quebrado.
            throw new IllegalStateException("SHA-256 indisponível nesta JVM", e);
        }
    }
}
