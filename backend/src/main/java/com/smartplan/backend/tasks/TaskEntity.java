package com.smartplan.backend.tasks;

import com.smartplan.backend.auth.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "calendar_task")
public class TaskEntity {
    @Id
    @Column(length = 80, nullable = false)
    private String id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "task_date", nullable = false)
    private LocalDate date;

    @Column(name = "start_time", nullable = false)
    private LocalTime start;

    @Column(name = "end_time", nullable = false)
    private LocalTime end;

    @Column(length = 2000)
    private String note;

    @Column(nullable = false)
    private boolean done;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = true)
    private UserEntity owner;

    protected TaskEntity() {
    }

    public TaskEntity(String id, String title, LocalDate date, LocalTime start,
                      LocalTime end, String note, boolean done) {
        this.id = id;
        this.title = title;
        this.date = date;
        this.start = start;
        this.end = end;
        this.note = note;
        this.done = done;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public LocalDate getDate() { return date; }
    public LocalTime getStart() { return start; }
    public LocalTime getEnd() { return end; }
    public String getNote() { return note; }
    public boolean isDone() { return done; }
    public UserEntity getOwner() { return owner; }

    public void setOwner(UserEntity owner) {
        this.owner = owner;
    }
}