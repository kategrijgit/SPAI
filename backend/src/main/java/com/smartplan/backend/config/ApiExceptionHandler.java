package com.smartplan.backend.config;

import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Zwraca błędy API w jednym formacie: {"status": 400, "message": "..."}.
 * Frontend pokazuje pole "message" użytkownikowi.
 */
@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, Object>> handleStatus(ResponseStatusException exception) {
        String reason = exception.getReason() != null ? exception.getReason() : "Błąd żądania";
        return body(exception.getStatusCode(), reason);
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HandlerMethodValidationException.class,
            ConstraintViolationException.class
    })
    ResponseEntity<Map<String, Object>> handleValidation(Exception exception) {
        return body(HttpStatusCode.valueOf(400),
                "Nieprawidłowe dane. Sprawdź wymagane pola, daty (RRRR-MM-DD) i godziny (GG:MM).");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> handleUnreadable(HttpMessageNotReadableException exception) {
        return body(HttpStatusCode.valueOf(400), "Nieprawidłowy format danych (JSON).");
    }

    private ResponseEntity<Map<String, Object>> body(HttpStatusCode status, String message) {
        return ResponseEntity.status(status).body(Map.of("status", status.value(), "message", message));
    }
}
