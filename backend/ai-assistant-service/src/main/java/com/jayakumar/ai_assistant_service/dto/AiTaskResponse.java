package com.jayakumar.ai_assistant_service.dto;

public record AiTaskResponse(
        String result,
        String model,
        String outputFormat) {
}
