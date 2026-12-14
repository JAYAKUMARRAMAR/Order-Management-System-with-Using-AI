package com.jayakumar.ai_assistant_service.dto;

public record InventoryStockDetailsResponse(
        boolean found,
        String message,
        InventoryStockResponse stock) {
}
