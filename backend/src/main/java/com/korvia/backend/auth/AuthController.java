package com.korvia.backend.auth;

import com.korvia.backend.auth.dto.LoginRequest;
import com.korvia.backend.auth.dto.RegisterRequest;
import com.korvia.backend.auth.dto.TokenResponse;
import com.korvia.backend.user.UserResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Endpoints públicos de autenticação.
 *
 * O refresh token trafega somente em cookie HttpOnly (decisão D29): o JavaScript do navegador não consegue lê-lo.
 * Sem regra de negócio aqui: ela fica no AuthService.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** Nome do cookie que guarda o refresh token. */
    static final String REFRESH_COOKIE = "korvia_refresh";

    /** Restringe o cookie às rotas de autenticação: ele não é enviado às demais rotas da API. */
    private static final String COOKIE_PATH = "/api/auth";

    private final AuthService authService;
    private final TokenService tokenService;

    public AuthController(AuthService authService, TokenService tokenService) {
        this.authService = authService;
        this.tokenService = tokenService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return withSession(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }
        return withSession(authService.refresh(refreshToken));
    }

    /** Logout é idempotente: sem cookie, ainda assim apaga o cookie e responde 204. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            authService.logout(refreshToken);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString())
                .build();
    }

    /** Monta a resposta: access token no corpo, refresh token no cookie. */
    private ResponseEntity<TokenResponse> withSession(IssuedTokens tokens) {
        ResponseCookie cookie = refreshCookie(tokens.refreshToken(), tokenService.refreshTokenLifetime());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(TokenResponse.bearer(tokens.accessToken(), tokens.expiresInSeconds()));
    }

    private static ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)      // JavaScript não consegue ler
                .secure(true)        // só trafega por HTTPS (navegadores aceitam em localhost)
                .sameSite("Strict")  // não é enviado em requisições vindas de outro site
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }
}
