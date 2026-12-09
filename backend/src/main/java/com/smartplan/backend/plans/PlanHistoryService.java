package com.smartplan.backend.plans;

import com.smartplan.backend.auth.UserEntity;
import com.smartplan.backend.auth.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class PlanHistoryService {
    private static final DateTimeFormatter DISPLAY_DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru-RU"))
                    .withZone(ZoneId.of("Europe/Warsaw"));

    private final ArchivedPlanRepository plans;
    private final UserRepository users;

    public PlanHistoryService(ArchivedPlanRepository plans, UserRepository users) {
        this.plans = plans;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<ArchivedPlanResponse> getHistory(UUID ownerId) {
        return plans.findAllByOwner_IdOrderByCreatedAtDesc(ownerId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ArchivedPlanResponse archive(UUID ownerId, ArchivePlanRequest request) {
        if (request.completedCount() > request.tasksCount()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Число выполненных задач не может превышать общее число задач");
        }

        UserEntity owner = users.findById(ownerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Пользователь не найден"));

        ArchivedPlanEntity plan = new ArchivedPlanEntity(
                owner,
                request.title().trim(),
                Instant.now(),
                request.tasksCount(),
                request.completedCount(),
                request.sampleTasks()
        );

        return toResponse(plans.save(plan));
    }

    private ArchivedPlanResponse toResponse(ArchivedPlanEntity plan) {
        return new ArchivedPlanResponse(
                plan.getId().toString(),
                plan.getTitle(),
                DISPLAY_DATE.format(plan.getCreatedAt()),
                plan.getTasksCount(),
                plan.getCompletedCount(),
                plan.getSampleTasks()
        );
    }
}
