package com.jayakumar.ai_assistant_service.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

@Configuration
public class AuthServiceRestClientConfig {

    @Bean
    @Qualifier("authServiceRestClient")
    public RestClient authServiceRestClient(
            @Value("${auth-service.base-url:http://localhost:8090}") String baseUrl,
            @Value("${auth-service.internal-api-token}") String internalApiToken) {
        if (internalApiToken == null || internalApiToken.isBlank()) {
            throw new IllegalStateException(
                    "auth-service.internal-api-token must be configured");
        }

        return RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + internalApiToken)
                .build();
    }
}
