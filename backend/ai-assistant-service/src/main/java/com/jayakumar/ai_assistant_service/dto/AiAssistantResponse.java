package com.jayakumar.ai_assistant_service.dto;

import java.util.List;

public record AiAssistantResponse(
        String answer,
        String model,
        List<String> toolsUsed,
        List<String> sources) {
}
