package com.korvia.backend.project;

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
 * Projeto. O responsável (owner) é um User referenciado diretamente.
 * Os membros ficam em ProjectMember, e não como coleção aqui, para não carregar listas grandes sem necessidade.
 */
@Entity
@Table(name = "projects")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "description", length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ProjectStatus status;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    /** Lazy: o responsável só é carregado quando for usado. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Controle otimista: duas edições simultâneas não se sobrescrevem em silêncio. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Exigido pelo JPA. Não usar no código da aplicação. */
    protected Project() {
    }

    public Project(String name, String description, User owner, LocalDate startDate, LocalDate dueDate) {
        this.name = name.trim();
        this.description = description;
        this.owner = owner;
        this.status = ProjectStatus.ACTIVE;
        this.startDate = startDate;
        this.dueDate = dueDate;
    }

    public void archive() {
        this.status = ProjectStatus.ARCHIVED;
    }

    public boolean isArchived() {
        return status == ProjectStatus.ARCHIVED;
    }

    /** Altera os dados editáveis. Validação de período é feita antes, no Service, com mensagem para o usuário. */
    public void updateDetails(String name, String description, LocalDate startDate, LocalDate dueDate) {
        this.name = name.trim();
        this.description = description;
        this.startDate = startDate;
        this.dueDate = dueDate;
    }

    /** Troca o responsável. O Service confirma antes que o novo responsável é membro do projeto. */
    public void changeOwner(User newOwner) {
        this.owner = newOwner;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public ProjectStatus getStatus() {
        return status;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public User getOwner() {
        return owner;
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
