package com.smartplan.backend.tasks;

import com.smartplan.backend.auth.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Validated
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService service;
    private final CurrentUserService currentUser;

    public TaskController(TaskService service, CurrentUserService currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<TaskRequest> getTasks(@AuthenticationPrincipal Jwt jwt) {
        return service.getAll(currentUser.user(jwt));
    }

    @PutMapping("/batch")
    public List<TaskRequest> replaceTasks(
            @RequestBody List<@Valid TaskRequest> tasks,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return service.replaceAll(tasks, currentUser.user(jwt));
    }
}
