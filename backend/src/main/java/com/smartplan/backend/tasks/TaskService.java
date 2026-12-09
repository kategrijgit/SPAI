package com.smartplan.backend.tasks;

import com.smartplan.backend.auth.UserEntity;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class TaskService {
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm");

    private final TaskRepository repository;

    public TaskService(TaskRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public List<TaskRequest> getAll(UserEntity owner) {
        adoptOldTasks(owner);

        return repository.findAllByOwnerOrderByDateAscStartAsc(owner).stream()
                .map(this::toRequest)
                .toList();
    }

    @Transactional
    public List<TaskRequest> replaceAll(List<TaskRequest> tasks, UserEntity owner) {
        validateTasks(tasks);
        adoptOldTasks(owner);

        List<TaskEntity> entities = tasks.stream()
                .map(task -> toEntity(task, owner))
                .toList();

        repository.deleteAllByOwner(owner);

        return repository.saveAll(entities).stream()
                .map(this::toRequest)
                .toList();
    }

    private void adoptOldTasks(UserEntity owner) {
        List<TaskEntity> oldTasks = repository.findAllByOwnerIsNull();

        for (TaskEntity task : oldTasks) {
            task.setOwner(owner);
        }

        repository.saveAll(oldTasks);
    }

    private void validateTasks(List<TaskRequest> tasks) {
        if (tasks == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Список задач обязателен");
        }

        Set<String> ids = new HashSet<>();

        for (TaskRequest task : tasks) {
            if (task.start() != null && task.end() != null
                    && !LocalTime.parse(task.end(), TIME_FORMAT)
                    .isAfter(LocalTime.parse(task.start(), TIME_FORMAT))) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Время окончания должно быть позже времени начала");
            }

            if (task.id() != null && !ids.add(task.id())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "ID задач должны быть уникальными");
            }
        }
    }

    private TaskEntity toEntity(TaskRequest task, UserEntity owner) {
        TaskEntity entity = new TaskEntity(
                task.id(),
                task.title(),
                task.date(),
                LocalTime.parse(task.start(), TIME_FORMAT),
                LocalTime.parse(task.end(), TIME_FORMAT),
                task.note() == null ? "" : task.note(),
                task.done()
        );
        entity.setOwner(owner);
        return entity;
    }

    private TaskRequest toRequest(TaskEntity task) {
        return new TaskRequest(
                task.getId(),
                task.getTitle(),
                task.getDate(),
                task.getStart().format(TIME_FORMAT),
                task.getEnd().format(TIME_FORMAT),
                task.getNote(),
                task.isDone()
        );
    }
}