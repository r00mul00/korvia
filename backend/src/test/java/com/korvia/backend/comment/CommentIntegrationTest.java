package com.korvia.backend.comment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/** Testes de integração da Etapa 7: comentários em tarefas, autoria, permissões e estados. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CommentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    @Test
    void memberCreatesAndListsCommentsInChronologicalOrder() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        String taskId = createTask(owner, projectId, "Tarefa");

        addComment(owner, taskId, "Primeiro")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.body").value("Primeiro"))
                .andExpect(jsonPath("$.authorName").value("Usuário de Teste"))
                .andExpect(jsonPath("$.edited").value(false))
                .andExpect(jsonPath("$.authorEmail").doesNotExist());
        addComment(owner, taskId, "Segundo").andExpect(status().isCreated());

        mockMvc.perform(get("/api/tasks/" + taskId + "/comments").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].body").value("Primeiro"))
                .andExpect(jsonPath("$.content[1].body").value("Segundo"));
    }

    @Test
    void blankBodyIsRejected() throws Exception {
        User owner = newUser(UserRole.USER);
        String taskId = createTask(owner, createProject(owner, "Projeto"), "Tarefa");

        addComment(owner, taskId, "   ").andExpect(status().isBadRequest());
    }

    @Test
    void nonMemberCannotReadOrCommentAndGetsNotFound() throws Exception {
        User owner = newUser(UserRole.USER);
        User outsider = newUser(UserRole.USER);
        String taskId = createTask(owner, createProject(owner, "Projeto"), "Privada");

        mockMvc.perform(get("/api/tasks/" + taskId + "/comments").header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isNotFound());
        addComment(outsider, taskId, "Oi").andExpect(status().isNotFound());
    }

    @Test
    void onlyAuthorCanEdit_andEditIsMarked() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");
        String taskId = createTask(owner, projectId, "Tarefa");
        String commentId = createComment(owner, taskId, "Original");

        mockMvc.perform(put("/api/comments/" + commentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"body":"Alterado por outro"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/comments/" + commentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"body":"  Corrigido  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value("Corrigido"))
                .andExpect(jsonPath("$.edited").value(true))
                .andExpect(jsonPath("$.editedAt").isNotEmpty());
    }

    @Test
    void authorOrManagerCanDeleteButOtherMemberCannot() throws Exception {
        User owner = newUser(UserRole.USER);
        User manager = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        User other = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, manager, "MANAGER");
        addMember(owner, projectId, member, "MEMBER");
        addMember(owner, projectId, other, "MEMBER");
        String taskId = createTask(member, projectId, "Tarefa");
        String memberComment = createComment(member, taskId, "Do membro");
        String ownerComment = createComment(owner, taskId, "Do dono");

        // Outro membro não exclui comentário alheio.
        mockMvc.perform(delete("/api/comments/" + memberComment).header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isForbidden());

        // Gerente exclui comentário alheio.
        mockMvc.perform(delete("/api/comments/" + memberComment).header(HttpHeaders.AUTHORIZATION, bearer(manager)))
                .andExpect(status().isNoContent());

        // Autor exclui o próprio comentário.
        mockMvc.perform(delete("/api/comments/" + ownerComment).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());
    }

    @Test
    void archivedTaskBlocksNewComments() throws Exception {
        User owner = newUser(UserRole.USER);
        String taskId = createTask(owner, createProject(owner, "Projeto"), "Tarefa");
        mockMvc.perform(delete("/api/tasks/" + taskId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());

        addComment(owner, taskId, "Tarde demais").andExpect(status().isConflict());
    }

    @Test
    void unknownCommentIsNotFound() throws Exception {
        User user = newUser(UserRole.USER);

        mockMvc.perform(delete("/api/comments/" + UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Comentário não encontrado."));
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

    private String createTask(User actor, String projectId, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","priority":"LOW"}
                                """.formatted(title)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private org.springframework.test.web.servlet.ResultActions addComment(User actor, String taskId, String body)
            throws Exception {
        return mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"body":"%s"}
                        """.formatted(body)));
    }

    private String createComment(User actor, String taskId, String body) throws Exception {
        MvcResult result = addComment(actor, taskId, body).andExpect(status().isCreated()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private User newUser(UserRole role) {
        return userRepository.saveAndFlush(new User(
                "comment-" + UUID.randomUUID().toString().substring(0, 8) + "@korvia.test",
                "hash-de-teste", "Usuário de Teste", role));
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issueAccessToken(user, Instant.now());
    }
}
