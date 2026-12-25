package com.jayakumar.product.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class InventoryClient {

    private final RestClient restClient;

    public InventoryClient(

            @Value("${inventory-service.url}") String inventoryServiceUrl,
            @Value("${inventory.service.token}") String serviceToken) {

        if (serviceToken == null || serviceToken.isBlank()) {
            throw new IllegalStateException(
                    "INVENTORY_SERVICE_TOKEN must be configured");
        }

        this.restClient = RestClient.builder()
                .baseUrl(inventoryServiceUrl)
                .defaultHeader("X-Service-Token", serviceToken)
                .build();
    }

    public void createInventory(Long productId) {

        Map<String, Object> request = Map.of(
                "productId", productId,
                "availableQuantity", 100,
                "reservedQuantity", 0
        );

        restClient.post()
                .uri("/api/inventory")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }
}
