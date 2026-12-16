package com.smartplan.backend.ai;

import com.smartplan.backend.ai.dto.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class AiLiveTest {
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
        named = "RUN_AI_LIVE_TEST",
        matches = "true"
    )
    @Test
    void generateRealSchedule() {

        AiService service = new AiService(
            new OpenRouterClient(new OpenRouterKeyProvider("")),
            new AiValidator(),
            JsonMapper.builder().build()
        );

        GeneratePlanResponse result = service.generate(
            new GeneratePlanRequest(
                "Ułóż harmonogram na jutro. "
                + "Nauka Javy od 10:00 do 12:00. "
                + "Matematyka od 14:00 do 16:00.",
                ""
            )
        );

        System.out.println(result);

        assertEquals("ok", result.status());
        assertNotNull(result.tasks());
        assertFalse(result.tasks().isEmpty());
    }
}