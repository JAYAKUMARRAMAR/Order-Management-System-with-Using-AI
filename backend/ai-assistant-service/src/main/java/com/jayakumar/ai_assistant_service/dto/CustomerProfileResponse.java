package com.jayakumar.ai_assistant_service.dto;

public record CustomerProfileResponse(
        Long customerId,
        String username,
        String email,
        boolean emailVerified) {
}
