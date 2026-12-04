package com.jayakumar.ai_assistant_service.dto;

import java.util.Map;

public record AiTaskErrorResponse(
        String code,
        String message,
        Map<String, String> fieldErrors) {
}
