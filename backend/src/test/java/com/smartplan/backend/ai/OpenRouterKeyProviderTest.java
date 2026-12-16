package com.smartplan.backend.ai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenRouterKeyProviderTest {
    @TempDir
    Path home;

    @Test
    void savedKeyWinsThenEnvironmentThenBuiltIn() {
        Path file = home.resolve("openrouter-key");
        String[] env = {"sk-or-v1-from-environment-0000"};
        OpenRouterKeyProvider provider = new OpenRouterKeyProvider(file, () -> env[0], "sk-or-v1-built-in-key-000000");

        assertEquals(OpenRouterKeyProvider.Source.ENVIRONMENT, provider.current().orElseThrow().source());

        provider.save("sk-or-v1-saved-in-settings-0000");
        assertEquals("sk-or-v1-saved-in-settings-0000", provider.current().orElseThrow().value());
        assertEquals(OpenRouterKeyProvider.Source.SETTINGS, provider.current().orElseThrow().source());

        provider.clear();
        env[0] = null;
        assertEquals(OpenRouterKeyProvider.Source.BUILT_IN, provider.current().orElseThrow().source());
    }

    @Test
    void placeholderFromEnvExampleIsIgnored() {
        OpenRouterKeyProvider provider = new OpenRouterKeyProvider(
                home.resolve("openrouter-key"), () -> "replace_with_your_openrouter_api_key", null);
        assertTrue(provider.current().isEmpty());
    }

    @Test
    void previewHidesMiddleOfKey() {
        var key = new OpenRouterKeyProvider.Key("sk-or-v1-abcdefghijklmnop1234", OpenRouterKeyProvider.Source.SETTINGS);
        assertEquals("sk-or-v1…1234", key.preview());
    }
}
