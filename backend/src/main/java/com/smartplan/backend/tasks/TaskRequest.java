package com.smartplan.backend.tasks;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;
import java.time.LocalTime;

public record TaskRequest(
        @NotBlank @Size(max = 80) String id,
        @NotBlank @Size(max = 200) String title,
        @NotNull LocalDate date,
        @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String start,
        @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String end,
        @Size(max = 2000) String note,
        boolean done
) {
}
