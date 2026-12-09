package com.smartplan.backend.ai.dto;

import java.util.List;

/**
 * Zapytanie do generatora planu.
 *
 * @param prompt        opis planu od użytkownika (wymagany)
 * @param clarification odpowiedzi na pytania doprecyzowujące (opcjonalne)
 * @param busy          zajęte terminy z kalendarza; AI planuje poza nimi (opcjonalne)
 * @param previousPlan  wcześniej zaproponowany plan do poprawienia (opcjonalne)
 * @param change        poprawka do previousPlan, np. "przesuń basen na 18:00" (opcjonalne)
 */
public record GeneratePlanRequest(
    String prompt,
    String clarification,
    List<BusySlot> busy,
    List<AiTask> previousPlan,
    String change
) {
    public GeneratePlanRequest(String prompt, String clarification) {
        this(prompt, clarification, null, null, null);
    }
}
