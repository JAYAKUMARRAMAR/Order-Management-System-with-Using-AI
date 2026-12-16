package com.jayakumar.ai_assistant_service.controller;

import com.jayakumar.ai_assistant_service.dto.AiAssistantRequest;
import com.jayakumar.ai_assistant_service.dto.AiAssistantResponse;
import com.jayakumar.ai_assistant_service.service.AiAssistantService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/assistant")
public class AiAssistantController {

    private final AiAssistantService aiAssistantService;

    public AiAssistantController(AiAssistantService aiAssistantService) {
        this.aiAssistantService = aiAssistantService;
    }

    @PostMapping
    public ResponseEntity<AiAssistantResponse> execute(
            @Valid @RequestBody AiAssistantRequest request) {
        return ResponseEntity.ok(aiAssistantService.execute(request));
    }
}
