package com.smartplan.backend.plans;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Archiwizacja bieżącego kalendarza użytkownika. Serwer sam kopiuje zadania,
 * więc wystarczy nazwa planu. Inne pola (np. ze starego frontendu) są ignorowane.
 */
public record ArchivePlanRequest(
        @NotBlank @Size(max = 200) String title
) {
}
