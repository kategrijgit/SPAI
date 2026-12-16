package com.smartplan.backend;

import com.smartplan.backend.desktop.DesktopLauncher;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BackendApplication {

	public static void main(String[] args) {
		// Uruchomienie jako aplikacja (dwuklik, .app, .exe): sama konfiguracja i przeglądarka.
		if (DesktopLauncher.isDesktopLaunch(args) && !DesktopLauncher.prepare()) {
			return; // aplikacja już działa — otworzyliśmy ją w przeglądarce
		}
		SpringApplication.run(BackendApplication.class, args);
	}

}
