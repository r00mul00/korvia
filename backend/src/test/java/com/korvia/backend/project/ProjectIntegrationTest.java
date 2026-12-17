package com.korvia.backend.project;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.List;
import java.util.UUID;

/**
 * Testes de integração da Etapa 4: projetos, membros e papéis, pela camada HTTP completa.
 * Os usuários são criados direto no banco e autenticados por TokenService, o que deixa o foco nas regras.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProjectIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    // ---------- Criação e consulta ----------

    @Test
    void creatorBecomesOwnerAndResponsible() throws Exception {
        User creator = newUser(UserRole.USER);

        String projectId = createProject(creator, "Projeto Alfa");

        mockMvc.perform(get("/api/projects/" + projectId).header(HttpHeaders.AUTHORIZATION, bearer(creator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(creator.getId().toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/projects/" + projectId + "/members").header(HttpHeaders.AUTHORIZATION, bearer(creator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].role").value("OWNER"))
                .andExpect(jsonPath("$[0].userId").value(creator.getId().toString()));
    }

    @Test
    void dueDateBeforeStartDateIsRejectedWithMessage() throws Exception {
        User creator = newUser(UserRole.USER);

        mockMvc.perform(post("/api/projects")
                        .header(HttpHeaders.AUTHORIZATION, bearer(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Inválido","startDate":"2026-05-10","dueDate":"2026-05-01"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O prazo final não pode ser anterior à data de início."));
    }

    @Test
    void listShowsOnlyProjectsTheUserBelongsTo() throws Exception {
        User owner = newUser(UserRole.USER);
        User outsider = newUser(UserRole.USER);
        String projectId = createProject(owner, "Visível só para o dono");

        List<String> outsiderIds = projectIds(outsider);
        List<String> ownerIds = projectIds(owner);

        assertThat(outsiderIds).doesNotContain(projectId);
        assertThat(ownerIds).contains(projectId);
    }

    @Test
    void nonMemberGetsNotFoundNotForbidden() throws Exception {
        User owner = newUser(UserRole.USER);
        User outsider = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto privado");

        // 404 (e não 403) para não revelar que o projeto existe.
        mockMvc.perform(get("/api/projects/" + projectId).header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Projeto não encontrado."));
    }

    @Test
    void adminSeesAnyProject() throws Exception {
        User owner = newUser(UserRole.USER);
        User admin = newUser(UserRole.ADMIN);
        String projectId = createProject(owner, "Projeto de outro usuário");

        mockMvc.perform(get("/api/projects/" + projectId).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk());
        assertThat(projectIds(admin)).contains(projectId);
    }

    @Test
    void unknownProjectReturnsNotFound() throws Exception {
        User admin = newUser(UserRole.ADMIN);

        mockMvc.perform(get("/api/projects/" + UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidStatusFilterIsBadRequest() throws Exception {
        User user = newUser(UserRole.USER);

        mockMvc.perform(get("/api/projects?status=INEXISTENTE").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidSortFieldIsBadRequest() throws Exception {
        User user = newUser(UserRole.USER);

        mockMvc.perform(get("/api/projects?sort=senhaSecreta").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Campo de ordenação inválido."));
    }

    // ---------- Edição e arquivamento ----------

    @Test
    void memberCannotEditProject() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");

        mockMvc.perform(put("/api/projects/" + projectId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Tentativa de alteração"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void managerCanEditProject() throws Exception {
        User owner = newUser(UserRole.USER);
        User manager = newUser(UserRole.USER);
        String projectId = createProject(owner, "Nome antigo");
        addMember(owner, projectId, manager, "MANAGER");

        mockMvc.perform(put("/api/projects/" + projectId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Nome novo","description":"Atualizado por gerente"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nome novo"))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void responsibleCanBeChangedToAnotherMemberOnly() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        User outsider = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");

        // Não-membro não pode virar responsável.
        mockMvc.perform(put("/api/projects/" + projectId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Projeto","ownerId":"%s"}
                                """.formatted(outsider.getId())))
                .andExpect(status().isBadRequest());

        // Membro pode virar responsável.
        mockMvc.perform(put("/api/projects/" + projectId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Projeto","ownerId":"%s"}
                                """.formatted(member.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(member.getId().toString()));
    }

    @Test
    void archiveHidesNothingButBlocksChanges() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto a arquivar");
        addMember(owner, projectId, member, "MEMBER");

        mockMvc.perform(delete("/api/projects/" + projectId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());

        // Continua existindo, com status ARCHIVED (histórico preservado).
        mockMvc.perform(get("/api/projects/" + projectId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        // Alterações são recusadas.
        mockMvc.perform(put("/api/projects/" + projectId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Depois de arquivar"}
                                """))
                .andExpect(status().isConflict());

        User newcomer = newUser(UserRole.USER);
        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberBody(newcomer, "MEMBER")))
                .andExpect(status().isConflict());
    }

    @Test
    void memberCannotArchiveProject() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");

        mockMvc.perform(delete("/api/projects/" + projectId).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isForbidden());
    }

    // ---------- Membros e papéis ----------

    @Test
    void addingSameMemberTwiceIsConflict() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");

        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberBody(member, "MANAGER")))
                .andExpect(status().isConflict());
    }

    @Test
    void managerCannotGrantOwnerRole() throws Exception {
        User owner = newUser(UserRole.USER);
        User manager = newUser(UserRole.USER);
        User candidate = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, manager, "MANAGER");

        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberBody(candidate, "OWNER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCanGrantOwnerRole() throws Exception {
        User owner = newUser(UserRole.USER);
        User candidate = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");

        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberBody(candidate, "OWNER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("OWNER"));
    }

    @Test
    void lastOwnerCannotBeRemoved() throws Exception {
        User owner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");

        mockMvc.perform(delete("/api/projects/" + projectId + "/members/" + owner.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("O projeto precisa ter pelo menos um responsável."));
    }

    @Test
    void responsibleCannotBeRemovedWhileResponsibleEvenWithOtherOwners() throws Exception {
        User owner = newUser(UserRole.USER);
        User coOwner = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, coOwner, "OWNER");

        mockMvc.perform(delete("/api/projects/" + projectId + "/members/" + owner.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(coOwner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Transfira a responsabilidade do projeto para outro membro antes de remover este usuário."));
    }

    @Test
    void managerCannotRemoveOwner() throws Exception {
        User owner = newUser(UserRole.USER);
        User coOwner = newUser(UserRole.USER);
        User manager = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, coOwner, "OWNER");
        addMember(owner, projectId, manager, "MANAGER");

        mockMvc.perform(delete("/api/projects/" + projectId + "/members/" + coOwner.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(manager)))
                .andExpect(status().isForbidden());
    }

    @Test
    void memberCanLeaveProjectByThemselves() throws Exception {
        User owner = newUser(UserRole.USER);
        User member = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, member, "MEMBER");

        mockMvc.perform(delete("/api/projects/" + projectId + "/members/" + member.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/projects/" + projectId).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isNotFound());
    }

    @Test
    void memberCannotRemoveAnotherMember() throws Exception {
        User owner = newUser(UserRole.USER);
        User memberA = newUser(UserRole.USER);
        User memberB = newUser(UserRole.USER);
        String projectId = createProject(owner, "Projeto");
        addMember(owner, projectId, memberA, "MEMBER");
        addMember(owner, projectId, memberB, "MEMBER");

        mockMvc.perform(delete("/api/projects/" + projectId + "/members/" + memberB.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(memberA)))
                .andExpect(status().isForbidden());
    }

    // ---------- Auxiliares ----------

    private String createProject(User creator, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header(HttpHeaders.AUTHORIZATION, bearer(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","description":"Descrição de teste"}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private void addMember(User actor, String projectId, User member, String role) throws Exception {
        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberBody(member, role)))
                .andExpect(status().isCreated());
    }

    private List<String> projectIds(User user) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/projects?size=100")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.content[*].id");
    }

    private static String memberBody(User member, String role) {
        return """
                {"userId":"%s","role":"%s"}
                """.formatted(member.getId(), role);
    }

    private User newUser(UserRole role) {
        return userRepository.saveAndFlush(new User(
                "proj-" + UUID.randomUUID().toString().substring(0, 8) + "@korvia.test",
                "hash-de-teste",
                "Usuário de Teste",
                role));
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issueAccessToken(user, Instant.now());
    }
}
