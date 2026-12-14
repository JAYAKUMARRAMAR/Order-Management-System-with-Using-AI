package com.jayakumar.ai_assistant_service.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class ProductServiceRestClientConfig {

    @Bean
    @Qualifier("productServiceRestClient")
    public RestClient productServiceRestClient(
            @Value("${product-service.base-url:http://localhost:8081}") String baseUrl) {
        return RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }
}
