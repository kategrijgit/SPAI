package com.smartplan.backend.plans;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/plans")
public class PlanHistoryController {
    private final PlanHistoryService service;

    public PlanHistoryController(PlanHistoryService service) {
        this.service = service;
    }

    @GetMapping("/history")
    public List<ArchivedPlanResponse> getHistory(
            @AuthenticationPrincipal Jwt jwt
    ) {
        return service.getHistory(userId(jwt));
    }

    @PostMapping("/archive")
    public ArchivedPlanResponse archive(
            @Valid @RequestBody ArchivePlanRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return service.archive(userId(jwt), request);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
