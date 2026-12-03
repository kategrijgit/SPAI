package com.smartplan.backend.ai.dto;

public record AiTask(
    String id,
    String title,
    String date,
    String start,
    String end,
    String note,
    boolean done
) {}