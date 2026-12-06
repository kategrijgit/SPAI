package com.smartplan.backend.ai;

import com.smartplan.backend.ai.dto.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/plans")
public class AiController {

    private final AiService service;

    public AiController(AiService service) {
        this.service = service;
    }

    @PostMapping("/generate")
    public GeneratePlanResponse generate(
        @RequestBody GeneratePlanRequest request
    ) {
        return service.generate(request);
    }
}
