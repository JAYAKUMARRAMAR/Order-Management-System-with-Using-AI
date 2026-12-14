package com.jayakumar.ai_assistant_service.dto;

public record ProductDetailsResponse(
        boolean found,
        String message,
        ProductResponse product) {
}
