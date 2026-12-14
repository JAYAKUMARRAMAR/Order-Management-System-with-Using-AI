package com.jayakumar.ai_assistant_service.dto;

public record InventoryAvailabilityResponse(
        boolean found,
        String message,
        Long productId,
        int requestedQuantity,
        boolean available,
        int availableQuantity) {
}
