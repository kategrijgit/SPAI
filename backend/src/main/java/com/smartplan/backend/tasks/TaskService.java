package com.smartplan.backend.tasks;

import com.smartplan.backend.auth.UserEntity;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TaskService {
    public static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final TaskRepository repository;

    public TaskService(TaskRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<TaskRequest> getAll(UserEntity owner) {
        return repository.findAllByOwnerOrderByDateAscStartAsc(owner).stream()
                .map(TaskService::toResponse)
                .toList();
    }

    /** Wywoływać wewnątrz transakcji (np. z PlanHistoryService.archive). */
    public List<TaskEntity> getEntities(UserEntity owner) {
        return repository.findAllByOwnerOrderByDateAscStartAsc(owner);
    }

    /**
     * Zapisuje pełną listę zadań użytkownika: istniejące (po id) są aktualizowane,
     * nowe dodawane, a pominięte w żądaniu usuwane. Identyfikatory zostają stabilne.
     */
    @Transactional
    public List<TaskRequest> replaceAll(List<TaskRequest> tasks, UserEntity owner) {
        validateTasks(tasks);

        List<TaskEntity> existing = repository.findAllByOwner(owner);
        Map<String, TaskEntity> existingById = existing.stream()
                .collect(Collectors.toMap(task -> String.valueOf(task.getId()), Function.identity()));

        Set<Long> kept = new HashSet<>();
        List<TaskEntity> toSave = new ArrayList<>();
        for (TaskRequest request : tasks) {
            TaskEntity entity = request.id() == null ? null : existingById.get(request.id().trim());
            if (entity == null) {
                entity = new TaskEntity(owner);
            } else {
                kept.add(entity.getId());
            }
            entity.update(
                    request.title().trim(),
                    request.date(),
                    LocalTime.parse(request.start(), TIME_FORMAT),
                    LocalTime.parse(request.end(), TIME_FORMAT),
                    request.note() == null ? "" : request.note().trim(),
                    request.done()
            );
            toSave.add(entity);
        }

        List<TaskEntity> removed = existing.stream()
                .filter(task -> !kept.contains(task.getId()))
                .toList();
        repository.deleteAll(removed);
        repository.saveAll(toSave);
        repository.flush();

        return getAll(owner);
    }

    private void validateTasks(List<TaskRequest> tasks) {
        if (tasks == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lista zadań jest wymagana");
        }
        Set<String> ids = new HashSet<>();
        for (TaskRequest task : tasks) {
            if (!LocalTime.parse(task.end(), TIME_FORMAT)
                    .isAfter(LocalTime.parse(task.start(), TIME_FORMAT))) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Godzina zakończenia musi być późniejsza niż godzina rozpoczęcia");
            }
            if (task.id() != null && !task.id().isBlank() && !ids.add(task.id().trim())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Identyfikatory zadań muszą być unikalne");
            }
        }
    }

    static TaskRequest toResponse(TaskEntity task) {
        return new TaskRequest(
                String.valueOf(task.getId()),
                task.getTitle(),
                task.getDate(),
                task.getStart().format(TIME_FORMAT),
                task.getEnd().format(TIME_FORMAT),
                task.getNote() == null ? "" : task.getNote(),
                task.isDone()
        );
    }
}
