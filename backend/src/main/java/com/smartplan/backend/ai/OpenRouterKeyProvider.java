package com.smartplan.backend.ai;

import com.smartplan.backend.desktop.DesktopLauncher;
import com.smartplan.backend.desktop.SpaiHome;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;
import java.util.function.Supplier;

/**
 * Skąd wziąć klucz OpenRouter, w kolejności:
 * 1. zapisany w Ustawieniach aplikacji (plik openrouter-key w folderze danych),
 * 2. zmienna środowiskowa OPENROUTER_API_KEY (np. z .env przez run-local),
 * 3. klucz wbudowany przy budowaniu aplikacji (desktop-build.properties, z GitHub Secrets).
 */
@Component
public class OpenRouterKeyProvider {
    public enum Source { SETTINGS, ENVIRONMENT, BUILT_IN }

    public record Key(String value, Source source) {
        /** Początek i koniec klucza, bez środka — do pokazania w Ustawieniach. */
        public String preview() {
            return value.length() <= 12
                    ? "…"
                    : value.substring(0, 8) + "…" + value.substring(value.length() - 4);
        }
    }

    static final String BUILD_FILE = "desktop-build.properties";

    private final Path settingsFile;
    private final Supplier<String> environment;
    private final String builtIn;

    @Autowired
    public OpenRouterKeyProvider(@Value("${spai.home:}") String home) {
        this(SpaiHome.resolve(home).resolve("openrouter-key"),
                () -> System.getenv("OPENROUTER_API_KEY"),
                loadBuiltIn());
    }

    OpenRouterKeyProvider(Path settingsFile, Supplier<String> environment, String builtIn) {
        this.settingsFile = settingsFile;
        this.environment = environment;
        this.builtIn = builtIn;
    }

    public Optional<Key> current() {
        String saved = readSettings();
        if (isPresent(saved)) {
            return Optional.of(new Key(saved, Source.SETTINGS));
        }
        String env = environment.get();
        if (isPresent(env)) {
            return Optional.of(new Key(env.strip(), Source.ENVIRONMENT));
        }
        if (isPresent(builtIn)) {
            return Optional.of(new Key(builtIn.strip(), Source.BUILT_IN));
        }
        return Optional.empty();
    }

    public void save(String key) {
        try {
            DesktopLauncher.writePrivate(settingsFile, key.strip());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void clear() {
        try {
            Files.deleteIfExists(settingsFile);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String readSettings() {
        try {
            return Files.isRegularFile(settingsFile)
                    ? Files.readString(settingsFile, StandardCharsets.UTF_8).strip()
                    : null;
        } catch (IOException e) {
            return null;
        }
    }

    private static boolean isPresent(String value) {
        return value != null && !value.isBlank()
                && !value.strip().equals("replace_with_your_openrouter_api_key");
    }

    static String loadBuiltIn() {
        try (InputStream in = OpenRouterKeyProvider.class.getClassLoader().getResourceAsStream(BUILD_FILE)) {
            if (in == null) {
                return null;
            }
            Properties properties = new Properties();
            properties.load(in);
            return properties.getProperty("openrouter.key");
        } catch (IOException e) {
            return null;
        }
    }
}
