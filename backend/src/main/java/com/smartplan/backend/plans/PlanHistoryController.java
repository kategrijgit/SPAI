package com.smartplan.backend.plans;

import com.smartplan.backend.auth.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/plans")
public class PlanHistoryController {
    private final PlanHistoryService service;
    private final CurrentUserService currentUser;

    public PlanHistoryController(PlanHistoryService service, CurrentUserService currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping("/history")
    public List<ArchivedPlanResponse> getHistory(@AuthenticationPrincipal Jwt jwt) {
        return service.getHistory(currentUser.userId(jwt));
    }

    @PostMapping("/archive")
    public ArchivedPlanResponse archive(
            @Valid @RequestBody ArchivePlanRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return service.archive(currentUser.user(jwt), request);
    }

    @DeleteMapping("/history/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(currentUser.userId(jwt), id);
    }
}
