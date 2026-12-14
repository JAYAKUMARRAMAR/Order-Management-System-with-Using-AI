package com.jayakumar.ai_assistant_service.dto;

import java.util.List;

public record ProductSearchResponse(
        List<ProductResponse> content,
        int number,
        int size,
        long totalElements,
        int totalPages,
        int numberOfElements,
        boolean first,
        boolean last,
        boolean empty) {
}
