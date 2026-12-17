package com.korvia.backend.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.korvia.backend.project.Project;
import com.korvia.backend.project.ProjectMember;
import com.korvia.backend.project.ProjectMemberRepository;
import com.korvia.backend.project.ProjectRepository;
import com.korvia.backend.project.ProjectRole;
import com.korvia.backend.project.ProjectStatus;
import com.korvia.backend.task.Task;
import com.korvia.backend.task.TaskPriority;
import com.korvia.backend.task.TaskRepository;
import com.korvia.backend.task.TaskStatus;
import com.korvia.backend.user.User;
import com.korvia.backend.user.UserRepository;
import com.korvia.backend.user.UserRole;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Testes de persistência da Etapa 2, contra o PostgreSQL real (perfil test).
 *
 * Cada teste roda em uma transação que sofre rollback ao final, então os testes não deixam dados no banco.
 * As restrições são testadas pelo banco, e não só pelo Java: o banco é a última linha de defesa.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PersistenceIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void persistsAndReloadsFullDomainGraph() {
        User owner = userRepository.saveAndFlush(newUser("owner-" + unique() + "@korvia.test"));
        Project project = projectRepository.saveAndFlush(new Project(
                "Projeto Alfa", "Descrição do projeto", owner, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
        projectMemberRepository.saveAndFlush(new ProjectMember(project, owner, ProjectRole.OWNER));
        Task task = taskRepository.saveAndFlush(new Task(
                project, "  Configurar CI  ", "Detalhes", owner, TaskPriority.HIGH, LocalDate.of(2026, 6, 30)));

        Task reloaded = taskRepository.findById(task.getId()).orElseThrow();

        assertThat(reloaded.getTitle()).isEqualTo("Configurar CI");
        assertThat(reloaded.getStatus()).isEqualTo(TaskStatus.BACKLOG);
        assertThat(reloaded.getPriority()).isEqualTo(TaskPriority.HIGH);
        assertThat(reloaded.getProject().getId()).isEqualTo(project.getId());
        assertThat(reloaded.getCreatedAt()).isNotNull();
        assertThat(reloaded.getCompletedAt()).isNull();
        assertThat(projectMemberRepository.existsByProjectIdAndUserId(project.getId(), owner.getId())).isTrue();
    }

    @Test
    void normalizesEmailToLowercaseBeforePersisting() {
        String mixedCase = "Ana." + unique() + "@Exemplo.COM";

        User saved = userRepository.saveAndFlush(newUser(mixedCase));

        assertThat(saved.getEmail()).isEqualTo(mixedCase.toLowerCase());
        assertThat(userRepository.findByEmail(mixedCase.toLowerCase())).isPresent();
    }

    @Test
    void rejectsDuplicateEmail() {
        String email = "dup-" + unique() + "@korvia.test";
        userRepository.saveAndFlush(newUser(email));

        assertThatThrownBy(() -> userRepository.saveAndFlush(newUser(email)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsSameUserTwiceInTheSameProject() {
        User owner = userRepository.saveAndFlush(newUser("m-" + unique() + "@korvia.test"));
        Project project = projectRepository.saveAndFlush(newProject(owner));
        projectMemberRepository.saveAndFlush(new ProjectMember(project, owner, ProjectRole.OWNER));

        assertThatThrownBy(() -> projectMemberRepository.saveAndFlush(
                new ProjectMember(project, owner, ProjectRole.MEMBER)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsDueDateBeforeStartDate() {
        User owner = userRepository.saveAndFlush(newUser("d-" + unique() + "@korvia.test"));
        Project invalid = new Project("Inválido", null, owner, LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 1));

        assertThatThrownBy(() -> projectRepository.saveAndFlush(invalid))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsDoneTaskWithoutCompletionDate() {
        User owner = userRepository.saveAndFlush(newUser("c-" + unique() + "@korvia.test"));
        Project project = projectRepository.saveAndFlush(newProject(owner));
        Task task = taskRepository.saveAndFlush(
                new Task(project, "Tarefa", null, owner, TaskPriority.LOW, null));

        // Tentativa de contornar o domínio: marca DONE direto no SQL, sem data de conclusão.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE tasks SET status = 'DONE' WHERE id = ?", task.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void changeStatusKeepsCompletionDateConsistent() {
        User owner = userRepository.saveAndFlush(newUser("k-" + unique() + "@korvia.test"));
        Project project = projectRepository.saveAndFlush(newProject(owner));
        Task task = taskRepository.saveAndFlush(
                new Task(project, "Tarefa", null, owner, TaskPriority.MEDIUM, null));

        // Caminho válido até DONE: BACKLOG -> TODO -> IN_PROGRESS -> IN_REVIEW -> DONE.
        task.changeStatus(TaskStatus.TODO);
        task.changeStatus(TaskStatus.IN_PROGRESS);
        task.changeStatus(TaskStatus.IN_REVIEW);
        task.changeStatus(TaskStatus.DONE);
        taskRepository.saveAndFlush(task);
        assertThat(taskRepository.findById(task.getId()).orElseThrow().getCompletedAt()).isNotNull();

        task.changeStatus(TaskStatus.IN_REVIEW);
        taskRepository.saveAndFlush(task);
        assertThat(taskRepository.findById(task.getId()).orElseThrow().getCompletedAt()).isNull();
    }

    @Test
    void incrementsVersionOnEveryUpdate() {
        User owner = userRepository.saveAndFlush(newUser("v-" + unique() + "@korvia.test"));
        Project project = projectRepository.saveAndFlush(newProject(owner));
        assertThat(project.getVersion()).isZero();

        project.archive();
        projectRepository.saveAndFlush(project);

        assertThat(project.getVersion()).isEqualTo(1L);
        assertThat(project.getStatus()).isEqualTo(ProjectStatus.ARCHIVED);
    }

    @Test
    void findsTasksByProjectAndStatus() {
        User owner = userRepository.saveAndFlush(newUser("q-" + unique() + "@korvia.test"));
        Project project = projectRepository.saveAndFlush(newProject(owner));
        Task todo = new Task(project, "A fazer", null, owner, TaskPriority.LOW, null);
        todo.changeStatus(TaskStatus.TODO);
        taskRepository.saveAndFlush(todo);
        taskRepository.saveAndFlush(new Task(project, "No backlog", null, owner, TaskPriority.LOW, null));

        assertThat(taskRepository.findAllByProjectIdAndStatus(project.getId(), TaskStatus.TODO))
                .extracting(Task::getTitle)
                .containsExactly("A fazer");
    }

    private User newUser(String email) {
        return new User(email, "$2a$10$hashdeteste000000000000000000000000000000000000000", "Usuário de Teste", UserRole.USER);
    }

    private Project newProject(User owner) {
        return new Project("Projeto " + unique(), "Descrição", owner, null, null);
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
