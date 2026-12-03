package com.smartplan.backend.ai.dto;

public record GeneratePlanRequest(
    String prompt,
    String clarification
) {}