package com.korvia.backend.task;

import com.korvia.backend.common.ConflictException;
import com.korvia.backend.project.Project;
import com.korvia.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Tarefa de um projeto.
 *
 * Invariante: completedAt é preenchida exatamente quando status == DONE.
 * Esta classe mantém a regra em changeStatus(), e o banco reforça a mesma regra com um CHECK.
 */
@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", length = 5000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "creator_id", nullable = false)
    private User creator;

    /** Responsável pela tarefa. Opcional. Que ele seja membro do projeto é regra do Service (Etapa 5). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private TaskPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TaskStatus status;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Exigido pelo JPA. Não usar no código da aplicação. */
    protected Task() {
    }

    public Task(Project project, String title, String description, User creator,
                TaskPriority priority, LocalDate dueDate) {
        this.project = project;
        this.title = title.trim();
        this.description = description;
        this.creator = creator;
        this.priority = priority;
        this.dueDate = dueDate;
        this.status = TaskStatus.BACKLOG;
    }

    /**
     * Altera o status mantendo a invariante de conclusão.
     * Não valida transições: isso será feito pelo Service na Etapa 5.
     */
    public void changeStatus(TaskStatus newStatus) {
        if (newStatus == this.status) {
            return; // mesmo status: nada a fazer
        }
        if (!this.status.canTransitionTo(newStatus)) {
            throw new ConflictException(
                    "Não é possível mover a tarefa de " + this.status + " para " + newStatus + ".");
        }
        this.status = newStatus;
        this.completedAt = (newStatus == TaskStatus.DONE) ? Instant.now() : null;
    }

    public void assignTo(User newAssignee) {
        this.assignee = newAssignee;
    }

    /** Edição dos dados. Status e responsável têm métodos próprios, com as suas regras. */
    public void updateDetails(String title, String description, TaskPriority priority, LocalDate dueDate) {
        this.title = title.trim();
        this.description = description;
        this.priority = priority;
        this.dueDate = dueDate;
    }

    /** Arquivamento: a tarefa deixa de aparecer nas listagens padrão, mas o registro é preservado. */
    public void archive() {
        if (this.archivedAt == null) {
            this.archivedAt = Instant.now();
        }
    }

    public boolean isArchived() {
        return archivedAt != null;
    }

    public boolean isOpen() {
        return status != TaskStatus.DONE;
    }

    /** Atrasada: não concluída e com prazo anterior a hoje (definição da especificação). */
    public boolean isOverdueOn(LocalDate today) {
        return isOpen() && dueDate != null && dueDate.isBefore(today);
    }

    public UUID getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public User getCreator() {
        return creator;
    }

    public User getAssignee() {
        return assignee;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
