package com.jayakumar.order.client;

import com.jayakumar.order.config.InventoryFeignConfig;
import com.jayakumar.order.dto.InventoryResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(
        name = "inventory-service",
        url = "${inventory-service.url}",
        configuration = InventoryFeignConfig.class,
        fallback = InventoryClientFallback.class
)
public interface InventoryClient {

    @PutMapping("/api/inventory/{productId}/reserve")
    InventoryResponse reserveStock(
            @PathVariable("productId") Long productId,
            @RequestParam("quantity") int quantity,
            @RequestHeader("Authorization") String authorization
    );

    @PutMapping("/api/inventory/{productId}/release")
    InventoryResponse releaseStock(
            @PathVariable("productId") Long productId,
            @RequestParam("quantity") int quantity
    );
}