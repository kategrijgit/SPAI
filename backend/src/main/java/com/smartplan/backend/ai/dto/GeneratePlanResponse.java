package com.smartplan.backend.ai.dto;

import java.util.List;

public record GeneratePlanResponse(
    String status,
    List<AiTask> tasks,
    List<String> questions,
    String message
) {}