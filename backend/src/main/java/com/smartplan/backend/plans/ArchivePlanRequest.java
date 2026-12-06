package com.smartplan.backend.plans;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ArchivePlanRequest(
        String id,
        @NotBlank @Size(max = 200) String title,
        String createdAt,
        @NotNull @Min(0) Integer tasksCount,
        @NotNull @Min(0) Integer completedCount,
        @NotNull @Size(max = 100)
        List<@NotBlank @Size(max = 200) String> sampleTasks
) {
}
