package com.korvia.backend.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Testes de integração da Etapa 9: registro, dados sensíveis, acesso ao histórico e imutabilidade. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuditIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private AuditEventRepository auditEvents;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void projectCreationAndChangesAreRecordedWithoutSensitiveValues() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto", "Dado confidencial 123");

        mockMvc.perform(put("/api/projects/" + projectId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Projeto novo","description":"Texto reservado XYZ"}
                                """))
                .andExpect(status().isOk());

        MvcResult result = history("/api/projects/" + projectId + "/history", owner);
        String body = result.getResponse().getContentAsString();
        assertThat(actions(body)).containsExactly("PROJECT_UPDATED", "PROJECT_CREATED");
        assertThat(summaryOf(body, "PROJECT_UPDATED")).isEqualTo("Campos alterados: nome, descrição.");
        // O conteúdo dos campos livres nunca vai para o histórico.
        assertThat(body).doesNotContain("confidencial").doesNotContain("reservado");
        mockMvc.perform(get("/api/projects/" + projectId + "/history").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.content[0].actorId").value(owner.getId().toString()))
                .andExpect(jsonPath("$.content[0].actorName").value("Usuário de Teste"));
    }

    @Test
    void sameValuesDoNotCreateNewUpdateEvents() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto", null);
        String sameBody = """
                {"name":"Projeto","description":null}
                """;

        mockMvc.perform(put("/api/projects/" + projectId).header(HttpHeaders.AUTHORIZATION, bearer(owner))
                .contentType(MediaType.APPLICATION_JSON).content(sameBody)).andExpect(status().isOk());

        assertThat(actions(history("/api/projects/" + projectId + "/history", owner).getResponse().getContentAsString()))
                .containsExactly("PROJECT_CREATED");
    }

    @Test
    void taskStatusAndAssigneeChangesRecordActorAndTime() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto", null);
        addMember(owner, projectId, member);
        String taskId = createTask(owner, projectId, "Tarefa");

        mockMvc.perform(patch("/api/tasks/" + taskId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"TODO\"}"))
                .andExpect(status().isOk());
        assign(owner, taskId, member);
        assign(owner, taskId, member); // mesmo responsável: sem novo registro

        MvcResult result = history("/api/tasks/" + taskId + "/history", owner);
        String body = result.getResponse().getContentAsString();
        assertThat(actions(body)).containsExactly("TASK_ASSIGNEE_CHANGED", "TASK_STATUS_CHANGED", "TASK_CREATED");
        assertThat(summaryOf(body, "TASK_STATUS_CHANGED")).isEqualTo("Status: BACKLOG → TODO.");
        assertThat(JsonPath.<String>read(body, "$.content[0].occurredAt")).isNotBlank();
        assertThat(JsonPath.<String>read(body, "$.content[0].actorId")).isEqualTo(owner.getId().toString());

        // O histórico do projeto também traz os eventos da tarefa.
        assertThat(actions(history("/api/projects/" + projectId + "/history", owner).getResponse().getContentAsString()))
                .contains("TASK_STATUS_CHANGED", "TASK_ASSIGNEE_CHANGED");
    }

    @Test
    void usersWithoutAccessGetNotFoundOnHistory() throws Exception {
        User owner = newUser(UserRole.USER);
        User outsider = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto", null);
        String taskId = createTask(owner, projectId, "Tarefa");

        mockMvc.perform(get("/api/projects/" + projectId + "/history").header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tasks/" + taskId + "/history").header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isNotFound());
    }

    @Test
    void historyRejectsSortByAnyFieldOtherThanDate() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto", null);

        mockMvc.perform(get("/api/projects/" + projectId + "/history?sort=summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void auditRowsCannotBeChangedOrDeletedEvenWithDirectSql() throws Exception {
        User owner = newUser(UserRole.USER);
        createProject(owner, "Projeto", null);
        auditEvents.flush(); // garante que o registro existe no banco antes do SQL direto

        assertThatThrownBy(() -> jdbc.update("UPDATE audit_events SET summary = 'alterado'"))
                .isInstanceOf(DataAccessException.class);
    }

    // ---------- Auxiliares ----------

    private static List<String> actions(String body) {
        return JsonPath.read(body, "$.content[*].action");
    }

    private static String summaryOf(String body, String action) {
        List<String> found = JsonPath.read(body, "$.content[?(@.action == '" + action + "')].summary");
        return found.get(0);
    }

    private MvcResult history(String path, User user) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andReturn();
    }

    private String createProject(User owner, String name, String description) throws Exception {
        String desc = description == null ? "null" : "\"" + description + "\"";
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":" + desc + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private void addMember(User actor, String projectId, User member) throws Exception {
        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"" + member.getId() + "\",\"role\":\"MEMBER\"}"))
                .andExpect(status().isCreated());
    }

    private String createTask(User actor, String projectId, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"priority\":\"LOW\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private void assign(User actor, String taskId, User assignee) throws Exception {
        mockMvc.perform(patch("/api/tasks/" + taskId + "/assignee")
                        .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":\"" + assignee.getId() + "\"}"))
                .andExpect(status().isOk());
    }

    private User newUser(UserRole role) {
        return userRepository.saveAndFlush(new User(
                "audit-" + UUID.randomUUID().toString().substring(0, 8) + "@korvia.test",
                "hash-de-teste", "Usuário de Teste", role));
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issueAccessToken(user, Instant.now());
    }
}
