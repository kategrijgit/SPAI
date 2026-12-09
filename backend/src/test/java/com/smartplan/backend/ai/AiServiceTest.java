package com.smartplan.backend.ai;

import com.smartplan.backend.ai.dto.AiTask;
import com.smartplan.backend.ai.dto.BusySlot;
import com.smartplan.backend.ai.dto.GeneratePlanRequest;
import com.smartplan.backend.ai.dto.GeneratePlanResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Testy AiService bez prawdziwego połączenia z OpenRouter (klient jest atrapą). */
class AiServiceTest {
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final OpenRouterClient client = mock(OpenRouterClient.class);
    private final AiService service = new AiService(client, new AiValidator(), mapper);

    /** Udaje odpowiedź OpenRouter, w której model zwrócił podaną treść. */
    private void modelReturns(String content) {
        String raw = mapper.writeValueAsString(Map.of(
                "choices", List.of(Map.of("message", Map.of("content", content)))));
        when(client.generate(anyString(), anyString())).thenReturn(raw);
    }

    private void modelReturns(Map<String, ?> answer) {
        modelReturns(mapper.writeValueAsString(answer));
    }

    @Test
    void offTopicRefusalShowsModelReason() {
        modelReturns(Map.of("status", "error",
                "message", "Mogę pomóc tylko w planowaniu czasu."));

        GeneratePlanResponse response = service.generate(
                new GeneratePlanRequest("Czy warto inwestować w bitcoin?", ""));

        assertEquals("error", response.status());
        assertEquals("Mogę pomóc tylko w planowaniu czasu.", response.message());
    }

    @Test
    void clarifyIsLimitedToTwoQuestions() {
        modelReturns(Map.of("status", "clarify",
                "questions", List.of("Który dzień?", "Ile trwa kino?", "Gdzie?", "Z kim?")));

        GeneratePlanResponse response = service.generate(
                new GeneratePlanRequest("Zaplanuj kino o 7 wieczorem", ""));

        assertEquals("clarify", response.status());
        assertEquals(List.of("Który dzień?", "Ile trwa kino?"), response.questions());
    }

    @Test
    void fencedJsonPlanIsAccepted() {
        modelReturns("```json\n" + mapper.writeValueAsString(Map.of("status", "ok",
                "tasks", List.of(Map.of("id", "1", "title", "Kino", "date", "2026-12-10",
                        "start", "19:00", "end", "21:00", "note", "Założenie: kino ok. 2 h",
                        "done", false)))) + "\n```");

        GeneratePlanResponse response = service.generate(
                new GeneratePlanRequest("Zaplanuj kino jutro o 19", ""));

        assertEquals("ok", response.status());
        assertEquals(1, response.tasks().size());
        assertEquals("Kino", response.tasks().get(0).title());
    }

    @Test
    void busySlotsAndPlanToEditAreSentToModel() {
        modelReturns(Map.of("status", "ok", "tasks", List.of(Map.of("id", "1",
                "title", "Basen", "date", "2026-12-10", "start", "18:00", "end", "19:00",
                "note", "", "done", false))));

        GeneratePlanRequest request = new GeneratePlanRequest(
                "Zaplanuj mi czwartek",
                "",
                List.of(new BusySlot("Wykład", "2026-12-10", "10:00", "12:00"),
                        new BusySlot("Zły wpis", "10.12.2026", "9", "10")),
                List.of(new AiTask("a", "Basen", "2026-12-10", "17:00", "18:00", "", false)),
                "przesuń basen na 18:00");
        service.generate(request);

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(client).generate(anyString(), userPrompt.capture());
        String sent = userPrompt.getValue();

        assertTrue(sent.contains("Busy slots"));
        assertTrue(sent.contains("2026-12-10 10:00-12:00 Wykład"));
        assertFalse(sent.contains("Zły wpis"), "niepoprawny termin powinien zostać pominięty");
        assertTrue(sent.contains("Current proposed plan"));
        assertTrue(sent.contains("\"Basen\""));
        assertTrue(sent.contains("Requested change: przesuń basen na 18:00"));
    }

    @Test
    void systemPromptContainsCurrentDateAndTime() {
        modelReturns(Map.of("status", "error", "message", "x"));

        service.generate(new GeneratePlanRequest("Plan na dziś", ""));

        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        verify(client).generate(systemPrompt.capture(), anyString());
        assertTrue(systemPrompt.getValue().contains("Current date: "));
        assertTrue(systemPrompt.getValue().contains("Current time: "));
    }
}
