package com.jayakumar.ai_assistant_service.client;

import java.util.List;

import com.jayakumar.ai_assistant_service.dto.OrderResponse;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class OrderServiceClient {

    private static final String REQUEST_FAILED_MESSAGE = "Order Service request failed.";
    private static final String ORDER_NOT_FOUND_MESSAGE = "Order not found.";

    private static final ParameterizedTypeReference<List<OrderResponse>> ORDER_LIST_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public OrderServiceClient(@Qualifier("orderServiceRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public List<OrderResponse> getMyOrders() {
        String token = getAuthenticatedToken();
        try {
            List<OrderResponse> orders = restClient.get()
                    .uri("/api/orders")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(ORDER_LIST_TYPE);
            if (orders == null) {
                throw new OrderServiceException(REQUEST_FAILED_MESSAGE);
            }
            return List.copyOf(orders);
        } catch (RestClientException exception) {
            throw safeDownstreamException(exception, false);
        }
    }

    public OrderResponse getOrderDetails(long orderId) {
        String token = getAuthenticatedToken();
        try {
            OrderResponse order = restClient.get()
                    .uri("/api/orders/{orderId}", orderId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(OrderResponse.class);
            if (order == null) {
                throw new OrderServiceException(REQUEST_FAILED_MESSAGE);
            }
            return order;
        } catch (RestClientException exception) {
            throw safeDownstreamException(exception, true);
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
            RestClientException exception,
            boolean orderDetailsRequest) {
        if (orderDetailsRequest
                && exception instanceof RestClientResponseException responseException
                && responseException.getStatusCode().value() == 404) {
            return new OrderNotFoundException(ORDER_NOT_FOUND_MESSAGE);
        }
        return new OrderServiceException(REQUEST_FAILED_MESSAGE);
    }

    public static class OrderNotFoundException extends RuntimeException {

        public OrderNotFoundException(String message) {
            super(message);
        }
    }
}
