package com.jayakumar.ai_assistant_service.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OllamaChatRequest(
        String model,
        List<OllamaMessage> messages,
        boolean stream,
        Boolean think,
        OllamaGenerationOptions options) {

    public OllamaChatRequest(String model, List<OllamaMessage> messages, boolean stream) {
        this(model, messages, stream, null, null);
    }
}
