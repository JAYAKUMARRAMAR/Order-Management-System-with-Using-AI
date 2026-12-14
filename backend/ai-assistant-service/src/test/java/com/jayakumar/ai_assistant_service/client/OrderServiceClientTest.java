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

import com.jayakumar.ai_assistant_service.dto.OrderResponse;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class OrderServiceClientTest {

    private static final String BASE_URL = "http://localhost:8083";
    private static final String TOKEN = "order-client-test-jwt";

    private MockRestServiceServer server;
    private OrderServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OrderServiceClient(builder.build());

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
    void getMyOrdersSendsOnlyAuthenticatedBearerTokenToGetEndpoint() {
        server.expect(requestTo(BASE_URL + "/api/orders"))
                .andExpect(method(GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andRespond(withSuccess("""
                        [{
                          "id": 123,
                          "customerId": 42,
                          "status": "CONFIRMED",
                          "totalAmount": 25.50,
                          "createdAt": "2026-12-12T10:15:30",
                          "items": [{
                            "itemId": 1,
                            "productId": 9,
                            "quantity": 2,
                            "price": 12.75,
                            "subtotal": 25.50
                          }]
                        }]
                        """, MediaType.APPLICATION_JSON));

        List<OrderResponse> orders = client.getMyOrders();

        assertEquals(1, orders.size());
        assertEquals(123L, orders.get(0).id());
        assertEquals(42L, orders.get(0).customerId());
        assertEquals(1L, orders.get(0).items().get(0).itemId());
        assertEquals(9L, orders.get(0).items().get(0).productId());
        server.verify();
    }

    @Test
    void getOrderDetailsSendsAuthenticatedBearerTokenToGetEndpoint() {
        server.expect(requestTo(BASE_URL + "/api/orders/321"))
                .andExpect(method(GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andRespond(withSuccess("""
                        {
                          "id": 321,
                          "customerId": 42,
                          "status": "CONFIRMED",
                          "totalAmount": 15.00,
                          "createdAt": "2026-12-12T10:15:30",
                          "items": []
                        }
                        """, MediaType.APPLICATION_JSON));

        OrderResponse order = client.getOrderDetails(321);

        assertEquals(321L, order.id());
        assertEquals(42L, order.customerId());
        server.verify();
    }

    @Test
    void mapsDetail404ToGenericNotFound() {
        server.expect(requestTo(BASE_URL + "/api/orders/999"))
                .andExpect(method(GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"Order not found with id: 999\"}"));

        OrderServiceClient.OrderNotFoundException exception = assertThrows(
                OrderServiceClient.OrderNotFoundException.class,
                () -> client.getOrderDetails(999));

        assertEquals("Order not found.", exception.getMessage());
        server.verify();
    }

    @Test
    void hidesUnauthorizedForbiddenAndUnexpectedDownstreamBodies() {
        List<HttpStatus> statuses = List.of(
                HttpStatus.UNAUTHORIZED,
                HttpStatus.FORBIDDEN,
                HttpStatus.INTERNAL_SERVER_ERROR);
        for (HttpStatus status : statuses) {
            server.expect(requestTo(BASE_URL + "/api/orders"))
                    .andExpect(method(GET))
                    .andRespond(withStatus(status)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body("{\"message\":\"sensitive downstream detail\"}"));
        }

        for (int i = 0; i < statuses.size(); i++) {
            OrderServiceException exception = assertThrows(
                    OrderServiceException.class,
                    client::getMyOrders);
            assertEquals("Order Service request failed.", exception.getMessage());
        }
        server.verify();
    }

    @Test
    void mapsConnectionErrorsToSafeFailure() throws Exception {
        server.expect(requestTo(BASE_URL + "/api/orders"))
                .andExpect(method(GET))
                .andRespond(withException(new IOException("private network detail")));

        OrderServiceException exception =
                assertThrows(OrderServiceException.class, client::getMyOrders);

        assertEquals("Order Service request failed.", exception.getMessage());
        server.verify();
    }

    @Test
    void rejectsRequestsWithoutJwtAuthentication() {
        SecurityContextHolder.clearContext();

        OrderServiceException exception =
                assertThrows(OrderServiceException.class, client::getMyOrders);

        assertEquals("Authenticated customer identity is required.", exception.getMessage());
        server.verify();
    }
}
