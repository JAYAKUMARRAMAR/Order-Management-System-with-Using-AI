package com.jayakumar.ai_assistant_service.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record OllamaGenerationOptions(
        @JsonProperty("num_predict") Integer numPredict,
        @JsonProperty("num_ctx") Integer numCtx) {
}
