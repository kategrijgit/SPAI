package com.smartplan.backend.plans;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalTime;

/** Kopia zadania w zarchiwizowanym planie: tabela {@code plan_tasks}. */
@Entity
@Table(name = "plan_tasks")
public class PlanTaskEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private PlanEntity plan;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "\"date\"", nullable = false)
    private LocalDate date;

    @Column(name = "start_time")
    private LocalTime start;

    @Column(name = "end_time")
    private LocalTime end;

    @Column(length = 2000)
    private String note;

    @Column(nullable = false)
    private boolean done;

    protected PlanTaskEntity() {
    }

    public PlanTaskEntity(PlanEntity plan, String title, LocalDate date, LocalTime start,
                          LocalTime end, String note, boolean done) {
        this.plan = plan;
        this.title = title;
        this.date = date;
        this.start = start;
        this.end = end;
        this.note = note;
        this.done = done;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public LocalDate getDate() { return date; }
    public LocalTime getStart() { return start; }
    public LocalTime getEnd() { return end; }
    public String getNote() { return note; }
    public boolean isDone() { return done; }
}
