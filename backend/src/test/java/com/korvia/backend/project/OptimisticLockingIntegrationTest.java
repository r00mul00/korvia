package com.korvia.backend.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.korvia.backend.user.User;
import com.korvia.backend.user.UserRepository;
import com.korvia.backend.user.UserRole;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.RollbackException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

/**
 * Prova do controle otimista (@Version): duas transações leem o mesmo projeto,
 * a primeira grava, e a segunda é recusada em vez de sobrescrever em silêncio.
 *
 * Sem @Transactional: as duas transações precisam ser reais e independentes, então os dados são
 * gravados de verdade e removidos no fim do teste.
 */
@SpringBootTest
@ActiveProfiles("test")
class OptimisticLockingIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID projectId;
    private UUID userId;

    @AfterEach
    void cleanUp() {
        if (projectId != null) {
            jdbcTemplate.update("delete from projects where id = ?", projectId); // remove membros por cascata
        }
        if (userId != null) {
            jdbcTemplate.update("delete from users where id = ?", userId);
        }
    }

    @Test
    void secondConcurrentEditIsRejectedInsteadOfOverwriting() {
        User owner = userRepository.saveAndFlush(new User(
                "lock-" + UUID.randomUUID().toString().substring(0, 8) + "@korvia.test",
                "hash-de-teste", "Usuário de Teste", UserRole.USER));
        userId = owner.getId();
        Project project = projectRepository.saveAndFlush(new Project("Original", null, owner, null, null));
        projectId = project.getId();

        EntityManager first = entityManagerFactory.createEntityManager();
        EntityManager second = entityManagerFactory.createEntityManager();
        try {
            first.getTransaction().begin();
            second.getTransaction().begin();

            // Ambas leem a mesma versão do projeto.
            Project editorA = first.find(Project.class, projectId);
            Project editorB = second.find(Project.class, projectId);

            editorA.updateDetails("Alterado por A", null, null, null);
            first.getTransaction().commit();

            editorB.updateDetails("Alterado por B", null, null, null);
            assertThatThrownBy(() -> second.getTransaction().commit())
                    .isInstanceOfAny(RollbackException.class, OptimisticLockException.class);
        } finally {
            if (first.getTransaction().isActive()) {
                first.getTransaction().rollback();
            }
            if (second.getTransaction().isActive()) {
                second.getTransaction().rollback();
            }
            first.close();
            second.close();
        }

        // O banco guarda a alteração de A, não a de B.
        String name = jdbcTemplate.queryForObject("select name from projects where id = ?", String.class, projectId);
        assertThat(name).isEqualTo("Alterado por A");
    }
}
