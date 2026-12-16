package com.smartplan.backend.settings;

import com.smartplan.backend.ai.OpenRouterKeyProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Ustawienia aplikacji: klucz OpenRouter i zamykanie aplikacji desktop.
 * Zmiana klucza i zamykanie działają tylko w trybie aplikacji (jeden użytkownik, własny komputer);
 * na serwerze klucz ustawia się zmienną OPENROUTER_API_KEY.
 */
@RestController
@RequestMapping("/api")
public class AppSettingsController {
    public record SettingsResponse(
            boolean desktop,
            boolean aiKeyConfigured,
            String aiKeySource,
            String aiKeyPreview
    ) {
    }

    public record AiKeyRequest(String key) {
    }

    private final OpenRouterKeyProvider keys;
    private final ConfigurableApplicationContext context;
    private final boolean desktop;

    public AppSettingsController(
            OpenRouterKeyProvider keys,
            ConfigurableApplicationContext context,
            @Value("${spai.desktop:false}") boolean desktop
    ) {
        this.keys = keys;
        this.context = context;
        this.desktop = desktop;
    }

    @GetMapping("/settings")
    public SettingsResponse settings() {
        return keys.current()
                .map(key -> new SettingsResponse(desktop, true,
                        key.source().name().toLowerCase().replace('_', '-'), key.preview()))
                .orElseGet(() -> new SettingsResponse(desktop, false, null, null));
    }

    @PutMapping("/settings/ai-key")
    public SettingsResponse saveAiKey(@RequestBody AiKeyRequest request) {
        requireDesktop();
        String key = request == null || request.key() == null ? "" : request.key().strip();
        if (key.length() < 20 || key.length() > 300 || key.chars().anyMatch(Character::isWhitespace)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "To nie wygląda na klucz OpenRouter (np. sk-or-v1-…)");
        }
        keys.save(key);
        return settings();
    }

    @DeleteMapping("/settings/ai-key")
    public SettingsResponse removeAiKey() {
        requireDesktop();
        keys.clear();
        return settings();
    }

    @PostMapping("/app/shutdown")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> shutdown() {
        requireDesktop();
        Thread stopper = new Thread(() -> {
            try {
                Thread.sleep(500); // najpierw wysyłamy odpowiedź do przeglądarki
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            System.exit(SpringApplication.exit(context, () -> 0));
        }, "smartplan-shutdown");
        stopper.setDaemon(false);
        stopper.start();
        return Map.of("message", "Aplikacja zostanie zamknięta.");
    }

    private void requireDesktop() {
        if (!desktop) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Dostępne tylko w aplikacji desktop. Na serwerze ustaw OPENROUTER_API_KEY.");
        }
    }
}
