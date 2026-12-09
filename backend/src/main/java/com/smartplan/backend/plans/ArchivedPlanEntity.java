package com.smartplan.backend.plans;

import com.smartplan.backend.auth.UserEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "archived_plan")
public class ArchivedPlanEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity owner;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "tasks_count", nullable = false)
    private int tasksCount;

    @Column(name = "completed_count", nullable = false)
    private int completedCount;

    @ElementCollection
    @CollectionTable(
            name = "archived_plan_sample_task",
            joinColumns = @JoinColumn(name = "plan_id")
    )
    @OrderColumn(name = "task_order")
    @Column(name = "task_title", nullable = false, length = 200)
    private List<String> sampleTasks = new ArrayList<>();

    protected ArchivedPlanEntity() {
    }

    public ArchivedPlanEntity(
            UserEntity owner,
            String title,
            Instant createdAt,
            int tasksCount,
            int completedCount,
            List<String> sampleTasks
    ) {
        this.owner = owner;
        this.title = title;
        this.createdAt = createdAt;
        this.tasksCount = tasksCount;
        this.completedCount = completedCount;
        this.sampleTasks = new ArrayList<>(sampleTasks);
    }

    public UUID getId() { return id; }
    public UserEntity getOwner() { return owner; }
    public String getTitle() { return title; }
    public Instant getCreatedAt() { return createdAt; }
    public int getTasksCount() { return tasksCount; }
    public int getCompletedCount() { return completedCount; }
    public List<String> getSampleTasks() { return List.copyOf(sampleTasks); }
}
