package com.jayakumar.ai_assistant_service.client;

import com.jayakumar.ai_assistant_service.dto.InventoryStockResponse;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class InventoryServiceClient {

    private static final String REQUEST_FAILED_MESSAGE = "Inventory Service request failed.";
    private static final String INVENTORY_NOT_FOUND_MESSAGE = "Inventory not found.";

    private final RestClient restClient;

    public InventoryServiceClient(
            @Qualifier("inventoryServiceRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public InventoryStockResponse getProductStock(long productId) {
        String token = getAuthenticatedToken();
        try {
            InventoryStockResponse stock = restClient.get()
                    .uri("/api/inventory/{productId}", productId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(InventoryStockResponse.class);
            if (stock == null) {
                throw new OrderServiceException(REQUEST_FAILED_MESSAGE);
            }
            return stock;
        } catch (RestClientException exception) {
            throw safeDownstreamException(exception);
        }
    }

    private static String getAuthenticatedToken() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)
                || !authentication.isAuthenticated()
                || jwtAuthentication.getToken().getTokenValue().isBlank()) {
            throw new OrderServiceException("Authenticated customer identity is required.");
        }
        return jwtAuthentication.getToken().getTokenValue();
    }

    private static RuntimeException safeDownstreamException(
            RestClientException exception) {
        if (exception instanceof RestClientResponseException responseException
                && responseException.getStatusCode().value() == 404) {
            return new InventoryNotFoundException(INVENTORY_NOT_FOUND_MESSAGE);
        }
        return new OrderServiceException(REQUEST_FAILED_MESSAGE);
    }

    public static class InventoryNotFoundException extends RuntimeException {

        public InventoryNotFoundException(String message) {
            super(message);
        }
    }
}
