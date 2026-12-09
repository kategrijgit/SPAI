package com.smartplan.backend.tasks;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Zadanie w API. {@code id} jest puste dla nowych zadań — serwer nadaje identyfikator.
 * Zadanie z id, którego użytkownik nie ma w bazie, też jest traktowane jako nowe.
 */
public record TaskRequest(
        @Size(max = 80) String id,
        @NotBlank @Size(max = 200) String title,
        @NotNull LocalDate date,
        @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String start,
        @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String end,
        @Size(max = 2000) String note,
        boolean done
) {
}
