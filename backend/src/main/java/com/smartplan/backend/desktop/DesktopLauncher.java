package com.smartplan.backend.desktop;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/**
 * Przygotowanie uruchomienia jako aplikacja (dwuklik, .app, .exe):
 * folder danych, sekret JWT, baza H2, wolny port, logi. Jeśli aplikacja już działa,
 * tylko otwiera przeglądarkę z działającą kopią.
 *
 * <p>Tryb aplikacji włącza się w pakiecie .app/.exe, z flagą --desktop albo gdy nie ustawiono JWT_SECRET
 * (skrypty run-local ustawiają go, więc tryb deweloperski działa jak dotąd).
 */
public final class DesktopLauncher {
    static final int PREFERRED_PORT = 8080;
    static final String HEALTH_MARKER = "SmartPlan AI backend";

    private DesktopLauncher() {
    }

    public static boolean isDesktopLaunch(String[] args) {
        // --desktop z linii poleceń albo -Dspai.desktop-launch=true z pakietu .app/.exe
        if (Arrays.asList(args).contains("--desktop")
                || "true".equals(System.getProperty("spai.desktop-launch"))) {
            return true;
        }
        String envSecret = System.getenv("JWT_SECRET");
        boolean secretGiven = (envSecret != null && !envSecret.isBlank())
                || System.getProperty("jwt.secret") != null
                || Arrays.stream(args).anyMatch(arg -> arg.startsWith("--jwt.secret"));
        return !secretGiven;
    }

    /**
     * Ustawia właściwości systemowe dla Springa.
     *
     * @return false, jeśli inna kopia aplikacji już działa (otwarto ją w przeglądarce)
     */
    public static boolean prepare() {
        Path home = SpaiHome.resolve();
        try {
            Files.createDirectories(home.resolve("data"));
            Files.createDirectories(home.resolve("logs"));

            Integer runningPort = runningInstancePort(home);
            if (runningPort != null) {
                openBrowser(url(runningPort));
                return false;
            }

            System.setProperty("spai.desktop", "true");
            System.setProperty("spai.home", home.toString());
            System.setProperty("jwt.secret", loadOrCreateSecret(home.resolve("jwt-secret")));
            System.setProperty("server.port", String.valueOf(choosePort(PREFERRED_PORT)));
            if (System.getProperty("spring.profiles.active") == null
                    && System.getenv("SPRING_PROFILES_ACTIVE") == null) {
                System.setProperty("spring.profiles.active", "local");
                System.setProperty("spring.datasource.url", h2Url(home));
            }
            System.setProperty("logging.file.name",
                    home.resolve("logs").resolve("smartplan.log").toString());
            return true;
        } catch (IOException | RuntimeException e) {
            writeStartupError(home, e);
            throw new IllegalStateException("Nie udało się przygotować aplikacji w " + home, e);
        }
    }

    static String loadOrCreateSecret(Path file) throws IOException {
        if (Files.isRegularFile(file)) {
            String existing = Files.readString(file, StandardCharsets.UTF_8).strip();
            try {
                if (Base64.getDecoder().decode(existing).length >= 32) {
                    return existing;
                }
            } catch (IllegalArgumentException damaged) {
                // uszkodzony plik — tworzymy nowy sekret (trzeba będzie zalogować się ponownie)
            }
        }
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String secret = Base64.getEncoder().encodeToString(bytes);
        writePrivate(file, secret);
        return secret;
    }

    /** Zapisuje plik dostępny tylko dla właściciela (tam, gdzie system to wspiera). */
    public static void writePrivate(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        try {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException ignored) {
            // Windows: plik i tak leży w profilu użytkownika
        }
    }

    static String h2Url(Path home) {
        String path = home.resolve("data").resolve("smartplan").toAbsolutePath()
                .toString().replace('\\', '/');
        return "jdbc:h2:file:" + path + ";DB_CLOSE_ON_EXIT=FALSE";
    }

    static int choosePort(int preferred) throws IOException {
        InetAddress loopback = InetAddress.getByName("127.0.0.1");
        try (ServerSocket socket = new ServerSocket(preferred, 0, loopback)) {
            return socket.getLocalPort();
        } catch (IOException busy) {
            try (ServerSocket socket = new ServerSocket(0, 0, loopback)) {
                return socket.getLocalPort();
            }
        }
    }

    static Integer runningInstancePort(Path home) {
        Path portFile = home.resolve("port");
        if (!Files.isRegularFile(portFile)) {
            return null;
        }
        try {
            int port = Integer.parseInt(Files.readString(portFile).strip());
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(1))
                    .build();
            HttpResponse<String> response = client.send(
                    HttpRequest.newBuilder(URI.create(url(port) + "api/health"))
                            .timeout(Duration.ofSeconds(2))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200 && response.body().contains(HEALTH_MARKER)
                    ? port : null;
        } catch (IOException | NumberFormatException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    public static String url(int port) {
        return "http://127.0.0.1:" + port + "/";
    }

    public static void openBrowser(String url) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        List<String> command;
        if (os.contains("mac")) {
            command = List.of("open", url);
        } else if (os.contains("win")) {
            command = List.of("rundll32", "url.dll,FileProtocolHandler", url);
        } else {
            command = List.of("xdg-open", url);
        }
        try {
            new ProcessBuilder(command).start();
        } catch (IOException e) {
            System.err.println("Otwórz w przeglądarce: " + url);
        }
    }

    private static void writeStartupError(Path home, Exception error) {
        try {
            StringWriter trace = new StringWriter();
            error.printStackTrace(new PrintWriter(trace));
            Files.createDirectories(home.resolve("logs"));
            Files.writeString(home.resolve("logs").resolve("startup-error.log"),
                    Instant.now() + "\n" + trace, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // nie ma gdzie zapisać błędu
        }
    }
}
