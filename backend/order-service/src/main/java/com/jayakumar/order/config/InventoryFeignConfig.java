package com.jayakumar.order.config;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;

public class InventoryFeignConfig {

    @Bean
    public RequestInterceptor inventoryServiceTokenInterceptor(
            @Value("${inventory.service.token}") String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalStateException(
                    "inventory.service.token must be configured");
        }

        return requestTemplate ->
                requestTemplate.header("X-Service-Token", token);
    }
}
