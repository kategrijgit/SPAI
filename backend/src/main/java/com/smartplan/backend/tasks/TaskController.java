package com.smartplan.backend.tasks;

import com.smartplan.backend.auth.UserEntity;
import com.smartplan.backend.auth.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@Validated
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService service;
    private final UserRepository users;

    public TaskController(TaskService service, UserRepository users) {
        this.service = service;
        this.users = users;
    }

    @GetMapping
    public List<TaskRequest> getTasks(@AuthenticationPrincipal Jwt jwt) {
        return service.getAll(findUser(jwt));
    }

    @PutMapping("/batch")
    public List<TaskRequest> replaceTasks(
            @RequestBody List<@Valid TaskRequest> tasks,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return service.replaceAll(tasks, findUser(jwt));
    }

    private UserEntity findUser(Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());

        return users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Пользователь не найден"));
    }
}