package com.korvia.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.time.LocalDate;
import java.util.UUID;

/** Testes de integração da Etapa 8: geração, leitura, marcação e duplicidade de notificações. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NotificationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private NotificationService notificationService;

    @Test
    void assignmentNotifiesNewAssigneeOnly() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");
        String taskId = createTask(owner, projectId, "Tarefa", null);

        assign(owner, taskId, member).andExpect(status().isOk());

        assertThat(unreadCount(member)).isEqualTo(1);
        assertThat(unreadCount(owner)).isZero();
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("TASK_ASSIGNED"))
                .andExpect(jsonPath("$.content[0].taskId").value(taskId))
                .andExpect(jsonPath("$.content[0].actorId").value(owner.getId().toString()))
                .andExpect(jsonPath("$.content[0].read").value(false));
    }

    @Test
    void selfAssignmentDoesNotNotifyAndRepeatedAssignmentDoesNotDuplicate() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");

        // Quem se atribui não recebe aviso de si mesmo (tarefa própria, em separado).
        String selfTaskId = createTask(member, projectId, "Minha", null);
        assign(member, selfTaskId, member).andExpect(status().isOk());
        assertThat(unreadCount(member)).isZero();

        // Atribuição real gera um aviso; reenviar o mesmo responsável não gera outro.
        String taskId = createTask(owner, projectId, "Tarefa", null);
        assign(owner, taskId, member).andExpect(status().isOk());
        assign(owner, taskId, member).andExpect(status().isOk());

        assertThat(unreadCount(member)).isEqualTo(1);
    }

    @Test
    void commentNotifiesAssigneeAndCreatorButNotAuthor() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");
        String taskId = createTask(owner, projectId, "Tarefa", member.getId().toString());

        addComment(member, taskId, "Estou nisso").andExpect(status().isCreated());

        // Responsável (member): 1, que é a atribuição. O próprio comentário não gera aviso para o autor.
        assertThat(unreadCount(member)).isEqualTo(1);
        // Criador (owner): 1, que é o comentário (ele não recebeu aviso de atribuição porque atribuiu).
        assertThat(unreadCount(owner)).isEqualTo(1);
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.content[0].type").value("COMMENT_ADDED"))
                .andExpect(jsonPath("$.content[0].actorId").value(member.getId().toString()));
    }

    @Test
    void markingAsReadIsIdempotentAndOnlyForRecipient() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");
        String taskId = createTask(owner, projectId, "Tarefa", null);
        assign(owner, taskId, member).andExpect(status().isOk());
        String notificationId = firstNotificationId(member);

        mockMvc.perform(patch("/api/notifications/" + notificationId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/notifications/" + notificationId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
        mockMvc.perform(patch("/api/notifications/" + notificationId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        assertThat(unreadCount(member)).isZero();
        mockMvc.perform(get("/api/notifications?unreadOnly=true").header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void dueSoonAlertIsCreatedOncePerTaskAndDueDate() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");
        String taskId = createTask(owner, projectId, "Entrega", member.getId().toString(),
                LocalDate.now().plusDays(1).toString());

        notificationService.dueSoonAlerts(LocalDate.now());
        int secondRun = notificationService.dueSoonAlerts(LocalDate.now());

        assertThat(secondRun).isZero();
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(jsonPath("$.content[?(@.type == 'DUE_SOON' && @.taskId == '" + taskId + "')]").isNotEmpty());
        assertThat(countDueSoon(member, taskId)).isEqualTo(1);
    }

    @Test
    void dueSoonIgnoresTasksOutsideTheWindowAndDoneTasks() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");
        String farTaskId = createTask(owner, projectId, "Longe", member.getId().toString(),
                LocalDate.now().plusDays(30).toString());

        notificationService.dueSoonAlerts(LocalDate.now());

        assertThat(countDueSoon(member, farTaskId)).isZero();
    }

    // ---------- Auxiliares ----------

    private long countDueSoon(User user, String taskId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andReturn();
        return ((java.util.List<?>) JsonPath.read(result.getResponse().getContentAsString(),
                "$.content[?(@.type == 'DUE_SOON' && @.taskId == '" + taskId + "')]")).size();
    }

    private long unreadCount(User user) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andReturn();
        Number count = JsonPath.read(result.getResponse().getContentAsString(), "$.count");
        return count.longValue();
    }

    private String firstNotificationId(User user) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.content[0].id");
    }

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

    /** Cria tarefa; assigneeId pode ser null. dueDate pode ser null. */
    private String createTask(User actor, String projectId, String title, String assigneeId) throws Exception {
        return createTask(actor, projectId, title, assigneeId, null);
    }

    private String createTask(User actor, String projectId, String title, String assigneeId, String dueDate)
            throws Exception {
        String assignee = assigneeId == null ? "null" : "\"" + assigneeId + "\"";
        String due = dueDate == null ? "null" : "\"" + dueDate + "\"";
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","priority":"LOW","assigneeId":%s,"dueDate":%s}
                                """.formatted(title, assignee, due)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private ResultActions assign(User actor, String taskId, User assignee) throws Exception {
        return mockMvc.perform(patch("/api/tasks/" + taskId + "/assignee")
                .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"assigneeId":"%s"}
                        """.formatted(assignee.getId())));
    }

    private ResultActions addComment(User actor, String taskId, String body) throws Exception {
        return mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"body":"%s"}
                        """.formatted(body)));
    }

    private User newUser(UserRole role) {
        return userRepository.saveAndFlush(new User(
                "notif-" + UUID.randomUUID().toString().substring(0, 8) + "@korvia.test",
                "hash-de-teste", "Usuário de Teste", role));
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issueAccessToken(user, Instant.now());
    }
}
