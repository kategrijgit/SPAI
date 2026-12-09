package com.smartplan.backend.plans;

import com.smartplan.backend.tasks.TaskRequest;

import java.util.List;

/**
 * Zarchiwizowany plan. {@code createdAt} w formacie ISO-8601 (UTC),
 * {@code tasks} to pełna kopia zadań z chwili archiwizacji.
 */
public record ArchivedPlanResponse(
        String id,
        String title,
        String createdAt,
        int tasksCount,
        int completedCount,
        List<String> sampleTasks,
        List<TaskRequest> tasks
) {
}
