package com.smartplan.backend.plans;

import java.util.List;

public record ArchivedPlanResponse(
        String id,
        String title,
        String createdAt,
        int tasksCount,
        int completedCount,
        List<String> sampleTasks
) {
}
