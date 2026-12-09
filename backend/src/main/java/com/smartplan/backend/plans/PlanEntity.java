package com.smartplan.backend.plans;

import com.smartplan.backend.auth.UserEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Zarchiwizowany plan: tabela {@code plans} z db/migrations/V1__initial_schema.sql. */
@Entity
@Table(name = "plans")
public class PlanEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity owner;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "plan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("date ASC, start ASC")
    private List<PlanTaskEntity> tasks = new ArrayList<>();

    protected PlanEntity() {
    }

    public PlanEntity(UserEntity owner, String title) {
        this.owner = owner;
        this.title = title;
        this.createdAt = Instant.now();
    }

    public void addTask(PlanTaskEntity task) {
        tasks.add(task);
    }

    public Long getId() { return id; }
    public UserEntity getOwner() { return owner; }
    public String getTitle() { return title; }
    public Instant getCreatedAt() { return createdAt; }
    public List<PlanTaskEntity> getTasks() { return tasks; }
}
