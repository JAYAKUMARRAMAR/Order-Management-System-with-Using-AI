package com.jayakumar.ai_assistant_service.client;

import java.util.List;

import com.jayakumar.ai_assistant_service.dto.ProductResponse;
import com.jayakumar.ai_assistant_service.dto.ProductSearchResponse;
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
public class ProductServiceClient {

    private static final String REQUEST_FAILED_MESSAGE = "Product Service request failed.";
    private static final String PRODUCT_NOT_FOUND_MESSAGE = "Product not found.";

    private static final ParameterizedTypeReference<List<ProductResponse>> PRODUCT_LIST_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public ProductServiceClient(@Qualifier("productServiceRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public List<ProductResponse> getAllProducts() {
        String token = getAuthenticatedToken();
        try {
            List<ProductResponse> products = restClient.get()
                    .uri("/api/products")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(PRODUCT_LIST_TYPE);
            if (products == null) {
                throw new OrderServiceException(REQUEST_FAILED_MESSAGE);
            }
            return List.copyOf(products);
        } catch (RestClientException exception) {
            throw safeDownstreamException(exception, false);
        }
    }

    public ProductResponse getProductDetails(long productId) {
        String token = getAuthenticatedToken();
        try {
            ProductResponse product = restClient.get()
                    .uri("/api/products/{productId}", productId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(ProductResponse.class);
            if (product == null) {
                throw new OrderServiceException(REQUEST_FAILED_MESSAGE);
            }
            return product;
        } catch (RestClientException exception) {
            throw safeDownstreamException(exception, true);
        }
    }

    public ProductSearchResponse searchProducts(
            String name,
            int page,
            int size,
            String sortBy,
            String direction) {
        String token = getAuthenticatedToken();
        try {
            ProductSearchResponse search = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/products/search")
                            .queryParam("name", name)
                            .queryParam("page", page)
                            .queryParam("size", size)
                            .queryParam("sortBy", sortBy)
                            .queryParam("direction", direction)
                            .build())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(ProductSearchResponse.class);
            if (search == null) {
                throw new OrderServiceException(REQUEST_FAILED_MESSAGE);
            }
            return search;
        } catch (RestClientException exception) {
            throw safeDownstreamException(exception, false);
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
            boolean productDetailsRequest) {
        if (productDetailsRequest
                && exception instanceof RestClientResponseException responseException
                && responseException.getStatusCode().value() == 404) {
            return new ProductNotFoundException(PRODUCT_NOT_FOUND_MESSAGE);
        }
        return new OrderServiceException(REQUEST_FAILED_MESSAGE);
    }

    public static class ProductNotFoundException extends RuntimeException {

        public ProductNotFoundException(String message) {
            super(message);
        }
    }
}
