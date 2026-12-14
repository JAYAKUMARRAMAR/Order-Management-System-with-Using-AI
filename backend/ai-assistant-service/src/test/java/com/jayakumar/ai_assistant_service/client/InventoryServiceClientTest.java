package com.jayakumar.ai_assistant_service.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.util.List;

import com.jayakumar.ai_assistant_service.dto.InventoryStockResponse;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class InventoryServiceClientTest {

    private static final String BASE_URL = "http://localhost:8082";
    private static final String TOKEN = "inventory-client-test-jwt";

    private MockRestServiceServer server;
    private InventoryServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new InventoryServiceClient(builder.build());

        Jwt jwt = Jwt.withTokenValue(TOKEN)
                .header("alg", "HS256")
                .claim("customerId", 42L)
                .build();
        SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getProductStockSendsAuthenticatedBearerToken() {
        server.expect(requestTo(BASE_URL + "/api/inventory/10"))
                .andExpect(method(GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andRespond(withSuccess("""
                        {
                          "id": "mongo-internal-id",
                          "productId": 10,
                          "availableQuantity": 12,
                          "reservedQuantity": 3
                        }
                        """, MediaType.APPLICATION_JSON));

        InventoryStockResponse stock = client.getProductStock(10);

        assertEquals(10L, stock.productId());
        assertEquals(12, stock.availableQuantity());
        assertEquals(3, stock.reservedQuantity());
        server.verify();
    }

    @Test
    void mapsInventory404ToGenericNotFound() {
        server.expect(requestTo(BASE_URL + "/api/inventory/999"))
                .andExpect(method(GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"Inventory not found for product: 999\"}"));

        InventoryServiceClient.InventoryNotFoundException exception = assertThrows(
                InventoryServiceClient.InventoryNotFoundException.class,
                () -> client.getProductStock(999));

        assertEquals("Inventory not found.", exception.getMessage());
        server.verify();
    }

    @Test
    void hidesUnauthorizedForbiddenAndUnexpectedDownstreamBodies() {
        List<HttpStatus> statuses = List.of(
                HttpStatus.UNAUTHORIZED,
                HttpStatus.FORBIDDEN,
                HttpStatus.INTERNAL_SERVER_ERROR);
        for (HttpStatus status : statuses) {
            server.expect(requestTo(BASE_URL + "/api/inventory/10"))
                    .andExpect(method(GET))
                    .andRespond(withStatus(status)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body("{\"message\":\"sensitive downstream detail\"}"));
        }

        for (int i = 0; i < statuses.size(); i++) {
            OrderServiceException exception = assertThrows(
                    OrderServiceException.class,
                    () -> client.getProductStock(10));
            assertEquals("Inventory Service request failed.", exception.getMessage());
        }
        server.verify();
    }

    @Test
    void mapsConnectionErrorsToSafeFailure() throws Exception {
        server.expect(requestTo(BASE_URL + "/api/inventory/10"))
                .andExpect(method(GET))
                .andRespond(withException(new IOException("private network detail")));

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> client.getProductStock(10));

        assertEquals("Inventory Service request failed.", exception.getMessage());
        server.verify();
    }

    @Test
    void rejectsRequestsWithoutJwtAuthentication() {
        SecurityContextHolder.clearContext();

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> client.getProductStock(10));

        assertEquals("Authenticated customer identity is required.", exception.getMessage());
        server.verify();
    }

    @Test
    void usesOnlyReadEndpointForStockLookup() {
        server.expect(requestTo(BASE_URL + "/api/inventory/10"))
                .andExpect(method(GET))
                .andRespond(withSuccess("""
                        {
                          "productId": 10,
                          "availableQuantity": 12,
                          "reservedQuantity": 3
                        }
                        """, MediaType.APPLICATION_JSON));

        client.getProductStock(10);

        server.verify();
    }
}
