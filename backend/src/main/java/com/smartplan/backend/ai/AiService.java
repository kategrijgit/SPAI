package com.smartplan.backend.ai;

import com.smartplan.backend.ai.dto.*;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class AiService {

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
            String systemPrompt = AiPrompt.SYSTEM_PROMPT
                + "\nCurrent date: "
                + LocalDate.now(ZoneId.of("Europe/Warsaw"));

            String userPrompt = request.prompt();

            if (request.clarification() != null
                    && !request.clarification().isBlank()) {
                userPrompt += "\nClarification: "
                    + request.clarification();
            }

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
                return result;
            }

            if ("error".equals(result.status())) {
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
