package com.smartplan.backend.ai;

import com.smartplan.backend.ai.dto.AiTask;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Component
public class AiValidator {

    public void validate(List<AiTask> tasks) {

        if (tasks == null || tasks.isEmpty()) {
            throw new IllegalArgumentException("Empty schedule");
        }

        for (AiTask task : tasks) {

            if (task.title() == null || task.title().isBlank()) {
                throw new IllegalArgumentException("Empty task title");
            }
            if (task.start() == null || task.end() == null
                || !task.start().matches("[0-9]{2}:[0-9]{2}")
                || !task.end().matches("[0-9]{2}:[0-9]{2}")) {

                throw new IllegalArgumentException("Invalid time format");
            }
            LocalDate.parse(task.date());

            LocalTime start = LocalTime.parse(task.start());
            LocalTime end = LocalTime.parse(task.end());

            if (!end.isAfter(start)) {
                throw new IllegalArgumentException("Invalid time range");
            }
        }

        for (int i = 0; i < tasks.size(); i++) {
            for (int j = i + 1; j < tasks.size(); j++) {

                AiTask a = tasks.get(i);
                AiTask b = tasks.get(j);

                if (!a.date().equals(b.date())) {
                    continue;
                }

                if (LocalTime.parse(a.start())
                        .isBefore(LocalTime.parse(b.end()))
                    && LocalTime.parse(b.start())
                        .isBefore(LocalTime.parse(a.end()))) {

                    throw new IllegalArgumentException("Overlapping tasks");
                }
            }
        }
    }
}