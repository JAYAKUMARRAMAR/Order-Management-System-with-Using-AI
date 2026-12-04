package com.jayakumar.ai_assistant_service.dto;

public record OllamaChatResponse(
        String model,
        OllamaMessage message,
        Boolean done) {
}
