package com.jayakumar.ai_assistant_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiTaskRequest(
        @NotBlank(message = "Role is required")
        @Size(max = 100, message = "Role cannot exceed 100 characters")
        String role,
        @NotBlank(message = "Instructions are required")
        @Size(max = 4000, message = "Instructions cannot exceed 4000 characters")
        String instructions,
        @Size(max = 4000, message = "Constraints cannot exceed 4000 characters")
        String constraints,
        @NotBlank(message = "Input is required")
        @Size(max = 10000, message = "Input cannot exceed 10000 characters")
        String input,
        @NotBlank(message = "Output format is required")
        @Size(max = 20, message = "Output format cannot exceed 20 characters")
        String outputFormat) {
}
