package com.korvia.backend.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.korvia.backend.auth.TokenService;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserRepository;
import com.korvia.backend.user.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Testes de integração da Etapa 10: indicadores, escopo de acesso, filtros e período. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DashboardIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    /**
     * Cenário: owner tem o projeto A (ativo) e o B (arquivado).
     * Em A: T1 BACKLOG LOW vencida ontem; T2 concluída hoje (DONE); T3 BACKLOG HIGH vence hoje;
     * T4 arquivada (não conta). Em B: T5 arquivada junto com o projeto (não conta).
     */
    @Test
    void indicatorsCountOnlyActiveProjectsAndUnarchivedTasks() throws Exception {
        User owner = newUser();
        String projectA = createProject(owner, "A");
        String projectB = createProject(owner, "B");
        createTask(owner, projectB, "Em projeto arquivado", "MEDIUM", null);
        mockMvc.perform(delete("/api/projects/" + projectB).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());

        createTask(owner, projectA, "Vencida", "LOW", LocalDate.now().minusDays(1).toString());
        String done = createTask(owner, projectA, "Concluída", "MEDIUM", null);
        moveToDone(owner, done);
        createTask(owner, projectA, "Vence hoje", "HIGH", LocalDate.now().toString());
        String archived = createTask(owner, projectA, "Arquivada", "CRITICAL", null);
        mockMvc.perform(delete("/api/tasks/" + archived).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeProjects").value(1))
                .andExpect(jsonPath("$.tasksByStatus.BACKLOG").value(2))
                .andExpect(jsonPath("$.tasksByStatus.TODO").value(0))
                .andExpect(jsonPath("$.tasksByStatus.IN_PROGRESS").value(0))
                .andExpect(jsonPath("$.tasksByStatus.DONE").value(1))
                .andExpect(jsonPath("$.overdueTasks").value(1))
                .andExpect(jsonPath("$.completedInPeriod").value(1))
                .andExpect(jsonPath("$.openTasksByPriority.LOW").value(1))
                .andExpect(jsonPath("$.openTasksByPriority.HIGH").value(1))
                .andExpect(jsonPath("$.openTasksByPriority.CRITICAL").value(0))
                .andExpect(jsonPath("$.openTasksByPriority.MEDIUM").value(0));
    }

    @Test
    void projectFilterNarrowsIndicatorsAndRequiresAccess() throws Exception {
        User owner = newUser();
        User outsider = newUser();
        String projectA = createProject(owner, "A");
        String projectC = createProject(owner, "C");
        createTask(owner, projectC, "Só no C", "LOW", null);

        mockMvc.perform(get("/api/dashboard?projectId=" + projectA).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeProjects").value(1))
                .andExpect(jsonPath("$.openTasksByPriority.LOW").value(0));

        mockMvc.perform(get("/api/dashboard?projectId=" + projectA).header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isNotFound());
    }

    @Test
    void usersSeeOnlyProjectsTheyBelongTo() throws Exception {
        User owner = newUser();
        User outsider = newUser();
        createProject(owner, "P1");
        createTask(owner, createProject(owner, "P2"), "Tarefa", "LOW", null);

        mockMvc.perform(get("/api/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeProjects").value(0))
                .andExpect(jsonPath("$.openTasksByPriority.LOW").value(0));
    }

    @Test
    void periodControlsCompletedTasksAndIsReturned() throws Exception {
        User owner = newUser();
        String projectId = createProject(owner, "P");
        String taskId = createTask(owner, projectId, "Concluída", "LOW", null);
        moveToDone(owner, taskId);
        LocalDate yesterday = LocalDate.now().minusDays(1);

        // Concluída hoje não aparece num período que termina ontem.
        mockMvc.perform(get("/api/dashboard?from=" + yesterday.minusDays(1) + "&to=" + yesterday)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedInPeriod").value(0))
                .andExpect(jsonPath("$.from").value(yesterday.minusDays(1).toString()))
                .andExpect(jsonPath("$.to").value(yesterday.toString()));

        // Período que inclui hoje.
        mockMvc.perform(get("/api/dashboard?from=" + LocalDate.now() + "&to=" + LocalDate.now())
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.completedInPeriod").value(1));
    }

    @Test
    void invalidPeriodIsRejected() throws Exception {
        User owner = newUser();
        mockMvc.perform(get("/api/dashboard?from=2026-12-10&to=2026-12-01")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/dashboard?from=2024-01-01&to=2026-12-01")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isBadRequest());
    }

    // ---------- Auxiliares ----------

    private void moveToDone(User owner, String taskId) throws Exception {
        for (String next : new String[] {"TODO", "IN_PROGRESS", "IN_REVIEW", "DONE"}) {
            mockMvc.perform(patch("/api/tasks/" + taskId + "/status")
                            .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"" + next + "\"}"))
                    .andExpect(status().isOk());
        }
    }

    private String createProject(User owner, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private String createTask(User actor, String projectId, String title, String priority, String dueDate)
            throws Exception {
        String due = dueDate == null ? "null" : "\"" + dueDate + "\"";
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"priority\":\"" + priority + "\",\"dueDate\":" + due + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private User newUser() {
        return userRepository.saveAndFlush(new User(
                "dash-" + UUID.randomUUID().toString().substring(0, 8) + "@korvia.test",
                "hash-de-teste", "Usuário de Teste", UserRole.USER));
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issueAccessToken(user, Instant.now());
    }
}
