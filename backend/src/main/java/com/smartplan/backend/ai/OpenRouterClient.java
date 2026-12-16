package com.smartplan.backend.ai;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.Map;
import java.util.List;

@Component
public class OpenRouterClient {

    private final RestClient client = RestClient.builder()
        .baseUrl("https://openrouter.ai/api/v1")
        .build();

    private final OpenRouterKeyProvider keys;

    public OpenRouterClient(OpenRouterKeyProvider keys) {
        this.keys = keys;
    }

    public String generate(String systemPrompt, String userPrompt) {

        String apiKey = keys.current()
            .map(OpenRouterKeyProvider.Key::value)
            .orElseThrow(() -> new IllegalStateException("API key is missing"));

        Map<String, Object> body = Map.of(
            "model", "openrouter/free",
            "messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
            )
        );

        return client.post()
            .uri("/chat/completions")
            .header("Authorization", "Bearer " + apiKey)
            .header("Content-Type", "application/json")
            .body(body)
            .retrieve()
            .body(String.class);
    }
}