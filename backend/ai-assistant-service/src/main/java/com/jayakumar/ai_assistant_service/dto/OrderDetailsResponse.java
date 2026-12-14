package com.jayakumar.ai_assistant_service.dto;

public record OrderDetailsResponse(
        boolean found,
        String message,
        OrderResponse order) {
}
