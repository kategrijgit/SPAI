package com.smartplan.backend.desktop;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** W trybie aplikacji: po starcie zapisuje port i otwiera przeglądarkę; przy zamknięciu sprząta. */
@Component
@ConditionalOnProperty(name = "spai.desktop", havingValue = "true")
public class DesktopLifecycle {
    private static final Logger log = LoggerFactory.getLogger(DesktopLifecycle.class);

    private final Environment environment;
    private final Path portFile;

    public DesktopLifecycle(Environment environment, @Value("${spai.home}") String home) {
        this.environment = environment;
        this.portFile = SpaiHome.resolve(home).resolve("port");
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() throws IOException {
        int port = Integer.parseInt(environment.getProperty("local.server.port",
                environment.getProperty("server.port", "8080")));
        Files.writeString(portFile, String.valueOf(port));
        String url = DesktopLauncher.url(port);
        log.info("SmartPlan AI działa: {}", url);
        if (!"false".equals(System.getProperty("spai.open-browser"))) {
            DesktopLauncher.openBrowser(url);
        }
    }

    @PreDestroy
    public void onShutdown() {
        try {
            Files.deleteIfExists(portFile);
        } catch (IOException ignored) {
            // przy następnym starcie i tak sprawdzamy, czy port odpowiada
        }
    }
}
