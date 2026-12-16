package com.jayakumar.ai_assistant_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiAssistantRequest(
        @NotBlank(message = "Message is required")
        @Size(max = 4000, message = "Message cannot exceed 4000 characters")
        String message) {
}
