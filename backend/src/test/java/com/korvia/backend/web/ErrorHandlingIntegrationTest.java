package com.korvia.backend.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.korvia.backend.auth.TokenService;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserRepository;
import com.korvia.backend.user.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

/** Testes da Etapa 11: erros padronizados, documentação da API e a rede de segurança de erro inesperado. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(ErrorHandlingIntegrationTest.FailingController.class)
class ErrorHandlingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    @Test
    void unknownRouteIsNotFoundNotServerError() throws Exception {
        mockMvc.perform(get("/api/nao-existe").header(HttpHeaders.AUTHORIZATION, bearer(newUser())))
                .andExpect(status().isNotFound());
    }

    @Test
    void wrongMethodIsMethodNotAllowedNotServerError() throws Exception {
        mockMvc.perform(delete("/api/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(newUser())))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unexpectedFailureReturnsGenericMessageWithoutTechnicalDetail() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/teste-falha").header(HttpHeaders.AUTHORIZATION, bearer(newUser())))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Erro interno do servidor. Tente novamente mais tarde."))
                .andReturn();
        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("segredo-tecnico").doesNotContain("Exception").doesNotContain("stackTrace");
    }

    @Test
    void apiDocumentationIsAvailableWithoutLogin() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/dashboard']").exists())
                .andExpect(jsonPath("$.paths['/api/projects/{projectId}/history']").exists());
    }

    /** Rota de teste que sempre falha, para exercitar a rede de segurança. Só existe neste teste. */
    @RestController
    static class FailingController {
        @GetMapping("/api/teste-falha")
        String fail() {
            throw new IllegalStateException("segredo-tecnico: detalhe interno que não pode vazar");
        }
    }

    private User newUser() {
        return userRepository.saveAndFlush(new User(
                "err-" + UUID.randomUUID().toString().substring(0, 8) + "@korvia.test",
                "hash-de-teste", "Usuário de Teste", UserRole.USER));
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issueAccessToken(user, Instant.now());
    }
}
