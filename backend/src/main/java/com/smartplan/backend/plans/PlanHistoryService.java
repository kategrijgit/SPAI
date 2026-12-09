package com.smartplan.backend.plans;

import com.smartplan.backend.auth.UserEntity;
import com.smartplan.backend.tasks.TaskEntity;
import com.smartplan.backend.tasks.TaskRequest;
import com.smartplan.backend.tasks.TaskService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalTime;
import java.util.List;

@Service
public class PlanHistoryService {
    private static final int SAMPLE_SIZE = 3;

    private final PlanRepository plans;
    private final TaskService tasks;

    public PlanHistoryService(PlanRepository plans, TaskService tasks) {
        this.plans = plans;
        this.tasks = tasks;
    }

    @Transactional(readOnly = true)
    public List<ArchivedPlanResponse> getHistory(Long ownerId) {
        return plans.findAllByOwner_IdOrderByCreatedAtDesc(ownerId).stream()
                .map(PlanHistoryService::toResponse)
                .toList();
    }

    /** Zapisuje kopię wszystkich bieżących zadań użytkownika jako nowy plan w historii. */
    @Transactional
    public ArchivedPlanResponse archive(UserEntity owner, ArchivePlanRequest request) {
        List<TaskEntity> current = tasks.getEntities(owner);
        if (current.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Kalendarz jest pusty — nie ma czego archiwizować");
        }
        PlanEntity plan = new PlanEntity(owner, request.title().trim());
        for (TaskEntity task : current) {
            plan.addTask(new PlanTaskEntity(
                    plan,
                    task.getTitle(),
                    task.getDate(),
                    task.getStart(),
                    task.getEnd(),
                    task.getNote(),
                    task.isDone()
            ));
        }
        return toResponse(plans.save(plan));
    }

    @Transactional
    public void delete(Long ownerId, Long planId) {
        PlanEntity plan = plans.findByIdAndOwner_Id(planId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Nie znaleziono planu"));
        plans.delete(plan);
    }

    private static ArchivedPlanResponse toResponse(PlanEntity plan) {
        List<TaskRequest> snapshot = plan.getTasks().stream()
                .map(task -> new TaskRequest(
                        String.valueOf(task.getId()),
                        task.getTitle(),
                        task.getDate(),
                        format(task.getStart()),
                        format(task.getEnd()),
                        task.getNote() == null ? "" : task.getNote(),
                        task.isDone()
                ))
                .toList();
        int completed = (int) snapshot.stream().filter(TaskRequest::done).count();
        List<String> sample = snapshot.stream()
                .limit(SAMPLE_SIZE)
                .map(TaskRequest::title)
                .toList();
        return new ArchivedPlanResponse(
                String.valueOf(plan.getId()),
                plan.getTitle(),
                plan.getCreatedAt().toString(),
                snapshot.size(),
                completed,
                sample,
                snapshot
        );
    }

    private static String format(LocalTime time) {
        return time == null ? null : time.format(TaskService.TIME_FORMAT);
    }
}
