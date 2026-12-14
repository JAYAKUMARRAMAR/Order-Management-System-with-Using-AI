package com.jayakumar.ai_assistant_service.dto;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long itemId,
        Long productId,
        Integer quantity,
        BigDecimal price,
        BigDecimal subtotal) {
}
