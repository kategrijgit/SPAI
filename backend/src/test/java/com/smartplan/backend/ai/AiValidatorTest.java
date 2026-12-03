package com.smartplan.backend.ai;

import com.smartplan.backend.ai.dto.AiTask;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AiValidatorTest {

    private final AiValidator validator = new AiValidator();

    private AiTask task(String start, String end) {
        return new AiTask(
            "1", "Study Java", "2026-12-03",
            start, end, "", false
        );
    }

    @Test
    void validSchedule() {
        assertDoesNotThrow(() ->
            validator.validate(List.of(
                task("10:00", "12:00"),
                task("13:00", "14:00")
            ))
        );
    }

    @Test
    void overlappingTasks() {
        assertThrows(IllegalArgumentException.class, () ->
            validator.validate(List.of(
                task("10:00", "12:00"),
                task("11:00", "13:00")
            ))
        );
    }

    @Test
    void invalidTimeRange() {
        assertThrows(IllegalArgumentException.class, () ->
            validator.validate(List.of(
                task("12:00", "10:00")
            ))
        );
    }

    @Test
    void emptySchedule() {
        assertThrows(IllegalArgumentException.class, () ->
            validator.validate(List.of())
        );
    }

    @Test
    void adjacentTasks() {
        assertDoesNotThrow(() ->
            validator.validate(List.of(
                task("10:00", "11:00"),
                task("11:00", "12:00")
            ))
        );
    }

    @Test
    void invalidTimeFormat() {
        assertThrows(Exception.class, () ->
            validator.validate(List.of(
                task("25:00", "26:00")
            ))
        );
    }
    @Test
    void timeWithSeconds() {
        assertThrows(IllegalArgumentException.class, () ->
            validator.validate(List.of(
                task("10:00:30", "12:00:30")
            ))
        );
    }
}
