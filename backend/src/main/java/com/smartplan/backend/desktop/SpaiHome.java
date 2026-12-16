package com.smartplan.backend.desktop;

import java.nio.file.Path;

/**
 * Folder z danymi aplikacji na komputerze użytkownika: baza H2, sekret JWT,
 * zapisany klucz OpenRouter, logi. Domyślnie ~/.smartplan, zmiana przez SPAI_HOME.
 */
public final class SpaiHome {
    private SpaiHome() {
    }

    public static Path resolve(String configured) {
        if (configured != null && !configured.isBlank()) {
            return Path.of(configured.strip());
        }
        String fromEnv = System.getenv("SPAI_HOME");
        if (fromEnv != null && !fromEnv.isBlank()) {
            return Path.of(fromEnv.strip());
        }
        return Path.of(System.getProperty("user.home"), ".smartplan");
    }

    public static Path resolve() {
        return resolve(System.getProperty("spai.home"));
    }
}
