package com.jayakumar.ai_assistant_service.dto;

public record InventoryStockResponse(
        Long productId,
        int availableQuantity,
        int reservedQuantity) {
}
