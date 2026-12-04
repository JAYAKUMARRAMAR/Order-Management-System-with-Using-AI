package com.jayakumar.ai_assistant_service.controller;

import com.jayakumar.ai_assistant_service.dto.AiTaskRequest;
import com.jayakumar.ai_assistant_service.dto.AiTaskResponse;
import com.jayakumar.ai_assistant_service.service.AiTaskService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/tasks")
public class AiTaskController {

    private final AiTaskService aiTaskService;

    public AiTaskController(AiTaskService aiTaskService) {
        this.aiTaskService = aiTaskService;
    }

    @PostMapping
    public ResponseEntity<AiTaskResponse> createTask(
            @Valid @RequestBody AiTaskRequest request) {
        return ResponseEntity.ok(aiTaskService.executeTask(request));
    }
}
