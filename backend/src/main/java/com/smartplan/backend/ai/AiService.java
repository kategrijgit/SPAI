package com.smartplan.backend.ai;

import com.smartplan.backend.ai.dto.*;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class AiService {

    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private static final Locale POLISH = Locale.forLanguageTag("pl-PL");
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    static final int MAX_QUESTIONS = 2;
    static final int MAX_BUSY_SLOTS = 100;
    static final int MAX_PLAN_TASKS = 60;

    private final OpenRouterClient client;
    private final AiValidator validator;
    private final JsonMapper mapper;

    public AiService(
        OpenRouterClient client,
        AiValidator validator,
        JsonMapper mapper
    ) {
        this.client = client;
        this.validator = validator;
        this.mapper = mapper;
    }

    public GeneratePlanResponse generate(GeneratePlanRequest request) {

        if (request == null || request.prompt() == null
                || request.prompt().isBlank()) {
            return error("Puste polecenie");
        }

        try {
            LocalDateTime now = LocalDateTime.now(WARSAW);
            String systemPrompt = AiPrompt.SYSTEM_PROMPT
                + "\nCurrent date: " + now.toLocalDate()
                + " (" + now.getDayOfWeek().getDisplayName(TextStyle.FULL, POLISH) + ")"
                + "\nCurrent time: " + now.toLocalTime().format(HH_MM)
                + " (Europe/Warsaw)";

            String userPrompt = buildUserPrompt(request);

            String raw = client.generate(systemPrompt, userPrompt);

            JsonNode root = mapper.readTree(raw);

            String content = root.path("choices")
                .path(0)
                .path("message")
                .path("content")
                .asText();

            GeneratePlanResponse result = mapper.readValue(
                stripCodeFence(content),
                GeneratePlanResponse.class
            );

            if ("ok".equals(result.status())) {

                validator.validate(result.tasks());

                List<AiTask> tasks = result.tasks().stream()
                    .map(task -> new AiTask(
                        UUID.randomUUID().toString(),
                        task.title(),
                        task.date(),
                        task.start(),
                        task.end(),
                        task.note() == null ? "" : task.note(),
                        false
                    ))
                    .toList();

                return new GeneratePlanResponse(
                    "ok", tasks, null, null
                );
            }

            if ("clarify".equals(result.status())
                    && result.questions() != null
                    && !result.questions().isEmpty()) {
                // Najwyżej 2 pytania naraz, żeby nie zasypywać użytkownika.
                List<String> questions = result.questions().stream()
                    .filter(q -> q != null && !q.isBlank())
                    .limit(MAX_QUESTIONS)
                    .toList();
                if (!questions.isEmpty()) {
                    return new GeneratePlanResponse("clarify", null, questions, null);
                }
            }

            if ("error".equals(result.status())) {
                // Pokazujemy wyjaśnienie modelu (np. "Mogę pomóc tylko w planowaniu czasu").
                String reason = result.message();
                if (reason != null && !reason.isBlank()) {
                    reason = reason.strip();
                    return error(reason.length() > 300 ? reason.substring(0, 300) + "…" : reason);
                }
                return error("Nie udało się wygenerować harmonogramu");
            }

            return error("Nieprawidłowa odpowiedź AI");

        } catch (IllegalStateException e) {
            if (!"API key is missing".equals(e.getMessage())) {
                return error("Błąd generowania harmonogramu. Spróbuj ponownie.");
            }
            return error("Generator AI nie jest skonfigurowany: brak klucza OPENROUTER_API_KEY na serwerze.");
        } catch (Exception e) {
            return error("Błąd generowania harmonogramu. Spróbuj ponownie.");
        }
    }

    /**
     * Treść wiadomości do AI: polecenie, odpowiedzi na pytania, zajęte terminy
     * z kalendarza oraz (przy poprawianiu) poprzedni plan i żądana zmiana.
     */
    String buildUserPrompt(GeneratePlanRequest request) {
        StringBuilder text = new StringBuilder(request.prompt().strip());

        if (request.clarification() != null && !request.clarification().isBlank()) {
            text.append("\nClarification: ").append(request.clarification().strip());
        }

        List<BusySlot> busy = request.busy() == null ? List.of() : request.busy().stream()
            .filter(AiService::isValidSlot)
            .limit(MAX_BUSY_SLOTS)
            .toList();
        if (!busy.isEmpty()) {
            text.append("\n\nBusy slots (already in the user's calendar, do not overlap):");
            for (BusySlot slot : busy) {
                text.append("\n- ").append(slot.date()).append(' ')
                    .append(slot.start()).append('-').append(slot.end());
                if (slot.title() != null && !slot.title().isBlank()) {
                    text.append(' ').append(shorten(slot.title().strip(), 80));
                }
            }
        }

        boolean editing = request.previousPlan() != null && !request.previousPlan().isEmpty()
            && request.change() != null && !request.change().isBlank();
        if (editing) {
            List<AiTask> previous = request.previousPlan().stream()
                .limit(MAX_PLAN_TASKS)
                .map(task -> new AiTask(null, task.title(), task.date(), task.start(),
                    task.end(), task.note() == null ? "" : task.note(), false))
                .toList();
            text.append("\n\nCurrent proposed plan (JSON):\n")
                .append(mapper.writeValueAsString(previous))
                .append("\n\nRequested change: ")
                .append(shorten(request.change().strip(), 1000));
        }

        return text.toString();
    }

    private static boolean isValidSlot(BusySlot slot) {
        return slot != null
            && slot.date() != null && slot.date().matches("\\d{4}-\\d{2}-\\d{2}")
            && slot.start() != null && slot.start().matches("\\d{2}:\\d{2}")
            && slot.end() != null && slot.end().matches("\\d{2}:\\d{2}");
    }

    private static String shorten(String value, int max) {
        return value.length() > max ? value.substring(0, max) + "…" : value;
    }

    // Darmowe modele często owijają JSON w blok ```json ... ```.
    static String stripCodeFence(String content) {
        String text = content == null ? "" : content.trim();
        if (text.startsWith("```")) {
            int firstLineEnd = text.indexOf('\n');
            int lastFence = text.lastIndexOf("```");
            if (firstLineEnd > 0 && lastFence > firstLineEnd) {
                text = text.substring(firstLineEnd + 1, lastFence).trim();
            }
        }
        return text;
    }

    private GeneratePlanResponse error(String message) {
        return new GeneratePlanResponse(
            "error", null, null, message
        );
    }
}
