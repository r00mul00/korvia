package com.korvia.backend.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserRepository;
import com.korvia.backend.user.UserRole;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Testes de integração da Etapa 3, pela camada HTTP completa (filtros de segurança incluídos).
 * O refresh token trafega em cookie HttpOnly (D29), e os testes verificam esse comportamento.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthIntegrationTest {

    private static final String PASSWORD = "senhaForte123";
    private static final String COOKIE = AuthController.REFRESH_COOKIE;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void registerCreatesUserWithoutExposingPassword() throws Exception {
        String email = newEmail();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void registerRejectsDuplicateEmailWithConflict() throws Exception {
        String email = newEmail();
        register(email);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void registerRejectsInvalidInputWithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nao-e-email","password":"curta","fullName":"Teste"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void loginReturnsAccessTokenInBodyAndRefreshTokenOnlyInHttpOnlyCookie() throws Exception {
        String email = newEmail();
        register(email);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresInSeconds").value(900))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();

        String setCookie = setCookieHeader(result);
        assertThat(setCookie).startsWith(COOKIE + "=");
        assertThat(setCookie).contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/auth");
    }

    @Test
    void loginWithWrongPasswordReturnsGenericUnauthorized() throws Exception {
        String email = newEmail();
        register(email);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, "senhaErrada999")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("E-mail ou senha inválidos."));
    }

    @Test
    void loginIsBlockedAfterTooManyFailedAttemptsEvenWithCorrectPassword() throws Exception {
        String email = newEmail();
        register(email);

        for (int i = 0; i < LoginThrottle.MAX_FAILURES_PER_ACCOUNT; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody(email, "senhaErrada999")))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void loginForUnknownEmailReturnsSameMessageAsWrongPassword() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(newEmail(), PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("E-mail ou senha inválidos."));
    }

    @Test
    void protectedEndpointWithoutTokenReturnsUnauthorizedJson() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/users/me"));
    }

    @Test
    void authenticatedUserReadsOwnProfile() throws Exception {
        String email = newEmail();
        register(email);
        String accessToken = login(email).accessToken();

        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void regularUserCannotListUsers() throws Exception {
        String email = newEmail();
        register(email);
        String accessToken = login(email).accessToken();

        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void adminCanListUsers() throws Exception {
        String adminEmail = newEmail();
        userRepository.saveAndFlush(new User(adminEmail, passwordEncoder.encode(PASSWORD),
                "Administrador de Teste", UserRole.ADMIN));
        String accessToken = login(adminEmail).accessToken();

        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void tamperedAccessTokenIsRejected() throws Exception {
        String email = newEmail();
        register(email);
        String accessToken = login(email).accessToken();
        // Altera a assinatura pelo primeiro caractere. O último caractere de uma assinatura
        // base64url tem bits de preenchimento: trocá-lo pode não mudar a assinatura decodificada.
        int signatureStart = accessToken.lastIndexOf('.') + 1;
        char first = accessToken.charAt(signatureStart);
        String tampered = accessToken.substring(0, signatureStart)
                + (first == 'A' ? 'B' : 'A')
                + accessToken.substring(signatureStart + 1);

        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesCookieAndOldOneCannotBeReused() throws Exception {
        String email = newEmail();
        register(email);
        TokenPair first = login(email);

        TokenPair rotated = refresh(first.refreshToken());
        assertThat(rotated.refreshToken()).isNotEqualTo(first.refreshToken());

        // O refresh token antigo já foi consumido.
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, first.refreshToken())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshWithoutCookieIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void reuseOfRevokedTokenRevokesAllSessionsOfTheUser() throws Exception {
        String email = newEmail();
        register(email);
        TokenPair session = login(email);
        TokenPair rotated = refresh(session.refreshToken());

        // Reuso do token antigo: possível roubo. Todas as sessões do usuário devem cair.
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, session.refreshToken())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, rotated.refreshToken())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesRefreshTokenAndClearsCookie() throws Exception {
        String email = newEmail();
        register(email);
        TokenPair session = login(email);

        MvcResult logout = mockMvc.perform(post("/api/auth/logout")
                        .cookie(new Cookie(COOKIE, session.refreshToken())))
                .andExpect(status().isNoContent())
                .andReturn();
        assertThat(setCookieHeader(logout)).contains("Max-Age=0");

        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, session.refreshToken())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutWithoutCookieStillSucceeds() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("Max-Age=0")));
    }

    @Test
    void corsAllowsConfiguredOriginWithCredentials() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void corsRejectsUnknownOrigin() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "https://site-malicioso.exemplo")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void inactiveUserCannotLogin() throws Exception {
        String email = newEmail();
        User user = userRepository.saveAndFlush(new User(email, passwordEncoder.encode(PASSWORD),
                "Usuário Inativo", UserRole.USER));
        user.deactivate();
        userRepository.saveAndFlush(user);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    // ----- auxiliares -----

    private void register(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerBody(email))).andExpect(status().isCreated());
    }

    private TokenPair login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return toTokenPair(result);
    }

    private TokenPair refresh(String refreshToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie(COOKIE, refreshToken)))
                .andExpect(status().isOk())
                .andReturn();
        return toTokenPair(result);
    }

    /** Access token vem do corpo; refresh token vem do cabeçalho Set-Cookie. */
    private static TokenPair toTokenPair(MvcResult result) throws Exception {
        String json = result.getResponse().getContentAsString();
        String accessToken = JsonPath.read(json, "$.accessToken");
        return new TokenPair(accessToken, extractCookieValue(setCookieHeader(result)));
    }

    private static String setCookieHeader(MvcResult result) {
        return result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
    }

    private static String extractCookieValue(String setCookie) {
        String prefix = COOKIE + "=";
        assertThat(setCookie).startsWith(prefix);
        int end = setCookie.indexOf(';');
        return setCookie.substring(prefix.length(), end < 0 ? setCookie.length() : end);
    }

    private static String registerBody(String email) {
        return """
                {"email":"%s","password":"%s","fullName":"Usuário de Teste"}
                """.formatted(email, PASSWORD);
    }

    private static String loginBody(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private static String newEmail() {
        return "auth-" + UUID.randomUUID().toString().substring(0, 8) + "@korvia.test";
    }

    private record TokenPair(String accessToken, String refreshToken) {
    }
}
