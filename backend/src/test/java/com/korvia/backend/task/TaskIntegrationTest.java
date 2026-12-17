package com.korvia.backend.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Testes de integração da Etapa 5: tarefas, Kanban, filtros, pesquisa, paginação e permissões. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TaskIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    // ---------- Criação e Kanban ----------

    @Test
    void newTaskStartsInBacklogWithCreatorRecorded() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Primeira tarefa","priority":"HIGH"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("BACKLOG"))
                .andExpect(jsonPath("$.creatorId").value(owner.getId().toString()))
                .andExpect(jsonPath("$.completedAt").doesNotExist())
                .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void assigneeMustBeProjectMember() throws Exception {
        User owner = newUser(UserRole.USER);
        User outsider = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Tarefa","priority":"LOW","assigneeId":"%s"}
                                """.formatted(outsider.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O responsável precisa ser membro do projeto."));
    }

    @Test
    void kanbanFlowSetsAndClearsCompletionDate() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        String taskId = createTask(owner, projectId, "Fluxo completo", "MEDIUM");

        for (String next : List.of("TODO", "IN_PROGRESS", "IN_REVIEW")) {
            changeStatus(owner, taskId, next).andExpect(status().isOk()).andExpect(jsonPath("$.status").value(next));
        }
        changeStatus(owner, taskId, "DONE")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.completedAt").isNotEmpty());

        // Reabrir: só para IN_REVIEW, e a data de conclusão é removida.
        changeStatus(owner, taskId, "IN_REVIEW")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").doesNotExist());
    }

    @Test
    void skippingAColumnIsConflict() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        String taskId = createTask(owner, projectId, "Tarefa", "LOW");

        changeStatus(owner, taskId, "DONE")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Não é possível mover a tarefa de BACKLOG para DONE."));
    }

    @Test
    void changingToSameStatusIsAccepted() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        String taskId = createTask(owner, projectId, "Tarefa", "LOW");

        changeStatus(owner, taskId, "BACKLOG").andExpect(status().isOk());
    }

    @Test
    void assignAndUnassignResponsible() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");
        String taskId = createTask(owner, projectId, "Tarefa", "LOW");

        mockMvc.perform(patch("/api/tasks/" + taskId + "/assignee")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assigneeId":"%s"}
                                """.formatted(member.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(member.getId().toString()));

        mockMvc.perform(patch("/api/tasks/" + taskId + "/assignee")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assigneeId":null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").doesNotExist());
    }

    @Test
    void editingIncrementsVersion() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        String taskId = createTask(owner, projectId, "Original", "LOW");

        mockMvc.perform(put("/api/tasks/" + taskId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Alterada","priority":"CRITICAL"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Alterada"))
                .andExpect(jsonPath("$.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.version").value(1));
    }

    // ---------- Listagem, filtros, pesquisa e ordenação ----------

    @Test
    void filtersByStatusPriorityAndAssignee() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");
        String taskA = createTask(owner, projectId, "Tarefa A", "HIGH");
        createTask(owner, projectId, "Tarefa B", "LOW");
        changeStatus(owner, taskA, "TODO").andExpect(status().isOk());
        mockMvc.perform(patch("/api/tasks/" + taskA + "/assignee")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assigneeId":"%s"}
                                """.formatted(member.getId())))
                .andExpect(status().isOk());

        assertThat(titles(owner, projectId, "status", "TODO")).containsExactly("Tarefa A");
        assertThat(titles(owner, projectId, "priority", "LOW")).containsExactly("Tarefa B");
        assertThat(titles(owner, projectId, "assigneeId", member.getId().toString())).containsExactly("Tarefa A");
    }

    @Test
    void titleSearchTreatsPercentSignAsLiteralText() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        createTask(owner, projectId, "Meta de 100% concluída", "LOW");
        createTask(owner, projectId, "Outra tarefa qualquer", "LOW");

        // "%" digitado pelo usuário é texto, não curinga: só a tarefa com o símbolo aparece.
        assertThat(titles(owner, projectId, "title", "%")).containsExactly("Meta de 100% concluída");
    }

    @Test
    void titleSearchIsCaseInsensitive() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        createTask(owner, projectId, "Relatório Mensal", "LOW");
        createTask(owner, projectId, "Outra", "LOW");

        assertThat(titles(owner, projectId, "title", "relatório")).containsExactly("Relatório Mensal");
    }

    @Test
    void paginationAndSortingByTitle() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        createTask(owner, projectId, "Caso C", "LOW");
        createTask(owner, projectId, "Caso A", "LOW");
        createTask(owner, projectId, "Caso B", "LOW");

        MvcResult page = mockMvc.perform(get("/api/projects/" + projectId + "/tasks?sort=title,asc&size=2")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andReturn();
        List<String> firstPage = JsonPath.read(page.getResponse().getContentAsString(), "$.content[*].title");
        assertThat(firstPage).containsExactly("Caso A", "Caso B");
    }

    @Test
    void sortingByNonWhitelistedFieldIsBadRequest() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");

        mockMvc.perform(get("/api/projects/" + projectId + "/tasks?sort=priority")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Campo de ordenação inválido."));
    }

    @Test
    void overdueFlagReflectsDueDateAndStatus() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Vencida","priority":"HIGH","dueDate":"2000-01-01"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overdue").value(true));

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"No prazo","priority":"HIGH","dueDate":"2999-01-01"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overdue").value(false));
    }

    // ---------- Arquivamento ----------

    @Test
    void archivedTasksAreHiddenUntilRequested() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        String taskId = createTask(owner, projectId, "Arquivar isto", "LOW");

        mockMvc.perform(delete("/api/tasks/" + taskId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());

        assertThat(titles(owner, projectId)).doesNotContain("Arquivar isto");
        assertThat(titles(owner, projectId, "includeArchived", "true")).contains("Arquivar isto");
    }

    @Test
    void archivedTaskCannotBeEdited() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        String taskId = createTask(owner, projectId, "Tarefa", "LOW");
        mockMvc.perform(delete("/api/tasks/" + taskId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/tasks/" + taskId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Depois","priority":"LOW"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void onlyCreatorOrManagerCanArchive() throws Exception {
        User owner = newUser(UserRole.USER);
        User creatorMember = newUser(UserRole.USER);
        User otherMember = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, creatorMember, "MEMBER");
        addMember(owner, projectId, otherMember, "MEMBER");
        String taskId = createTask(creatorMember, projectId, "Minha tarefa", "LOW");

        // Outro membro não arquiva a tarefa de outra pessoa.
        mockMvc.perform(delete("/api/tasks/" + taskId).header(HttpHeaders.AUTHORIZATION, bearer(otherMember)))
                .andExpect(status().isForbidden());

        // O próprio criador arquiva.
        mockMvc.perform(delete("/api/tasks/" + taskId).header(HttpHeaders.AUTHORIZATION, bearer(creatorMember)))
                .andExpect(status().isNoContent());
    }

    @Test
    void archivedProjectBlocksNewTasks() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        mockMvc.perform(delete("/api/projects/" + projectId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Tarde demais","priority":"LOW"}
                                """))
                .andExpect(status().isConflict());
    }

    // ---------- Acesso ----------

    @Test
    void nonMemberCannotSeeTaskAndGetsNotFound() throws Exception {
        User owner = newUser(UserRole.USER);
        User outsider = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        String taskId = createTask(owner, projectId, "Privada", "LOW");

        mockMvc.perform(get("/api/tasks/" + taskId).header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Tarefa não encontrada."));
    }

    @Test
    void unknownTaskIsNotFound() throws Exception {
        User user = newUser(UserRole.USER);

        mockMvc.perform(get("/api/tasks/" + UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isNotFound());
    }

    // ---------- Auxiliares ----------

    private String createProject(User owner, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s"}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private void addMember(User actor, String projectId, User member, String role) throws Exception {
        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":"%s","role":"%s"}
                                """.formatted(member.getId(), role)))
                .andExpect(status().isCreated());
    }

    private String createTask(User actor, String projectId, String title, String priority) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","priority":"%s"}
                                """.formatted(title, priority)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private ResultActions changeStatus(User actor, String taskId, String status) throws Exception {
        return mockMvc.perform(patch("/api/tasks/" + taskId + "/status")
                .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status":"%s"}
                        """.formatted(status)));
    }

    /**
     * Títulos retornados pela listagem. Os filtros entram como pares nome/valor em keyValues,
     * com .param(), para que o MockMvc não interprete caracteres como % ou acentos na URL.
     * size=100 evita que a paginação padrão esconda tarefas nos testes.
     */
    private List<String> titles(User actor, String projectId, String... keyValues) throws Exception {
        var request = get("/api/projects/" + projectId + "/tasks")
                .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                .param("size", "100");
        for (int i = 0; i < keyValues.length; i += 2) {
            request.param(keyValues[i], keyValues[i + 1]);
        }
        MvcResult result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.content[*].title");
    }

    private User newUser(UserRole role) {
        return userRepository.saveAndFlush(new User(
                "task-" + UUID.randomUUID().toString().substring(0, 8) + "@korvia.test",
                "hash-de-teste", "Usuário de Teste", role));
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issueAccessToken(user, Instant.now());
    }
}
