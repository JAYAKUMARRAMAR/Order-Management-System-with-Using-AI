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

import com.jayakumar.ai_assistant_service.dto.ProductResponse;
import com.jayakumar.ai_assistant_service.dto.ProductSearchResponse;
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

class ProductServiceClientTest {

    private static final String BASE_URL = "http://localhost:8081";
    private static final String TOKEN = "product-client-test-jwt";

    private MockRestServiceServer server;
    private ProductServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ProductServiceClient(builder.build());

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
    void getAllProductsSendsAuthenticatedBearerToken() {
        server.expect(requestTo(BASE_URL + "/api/products"))
                .andExpect(method(GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andRespond(withSuccess("""
                        [{
                          "id": 10,
                          "name": "Phone",
                          "description": "Smart phone",
                          "price": 799.99,
                          "category": "Electronics"
                        }]
                        """, MediaType.APPLICATION_JSON));

        List<ProductResponse> products = client.getAllProducts();

        assertEquals(1, products.size());
        assertEquals(10L, products.get(0).id());
        assertEquals("Phone", products.get(0).name());
        server.verify();
    }

    @Test
    void getProductDetailsSendsAuthenticatedBearerToken() {
        server.expect(requestTo(BASE_URL + "/api/products/10"))
                .andExpect(method(GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andRespond(withSuccess("""
                        {
                          "id": 10,
                          "name": "Phone",
                          "description": "Smart phone",
                          "price": 799.99,
                          "category": "Electronics"
                        }
                        """, MediaType.APPLICATION_JSON));

        ProductResponse product = client.getProductDetails(10);

        assertEquals(10L, product.id());
        assertEquals("Electronics", product.category());
        server.verify();
    }

    @Test
    void searchProductsSendsPaginationAndSortingParameters() {
        server.expect(requestTo(
                        BASE_URL
                                + "/api/products/search"
                                + "?name=phone&page=1&size=20&sortBy=price&direction=desc"))
                .andExpect(method(GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andRespond(withSuccess("""
                        {
                          "content": [{
                            "id": 10,
                            "name": "Phone",
                            "description": "Smart phone",
                            "price": 799.99,
                            "category": "Electronics"
                          }],
                          "number": 1,
                          "size": 20,
                          "totalElements": 21,
                          "totalPages": 2,
                          "numberOfElements": 1,
                          "first": false,
                          "last": true,
                          "empty": false
                        }
                        """, MediaType.APPLICATION_JSON));

        ProductSearchResponse response =
                client.searchProducts("phone", 1, 20, "price", "desc");

        assertEquals(1, response.content().size());
        assertEquals(1, response.number());
        assertEquals(20, response.size());
        assertEquals(21L, response.totalElements());
        assertEquals(2, response.totalPages());
        assertEquals(1, response.numberOfElements());
        assertEquals(false, response.first());
        assertEquals(true, response.last());
        assertEquals(false, response.empty());
        server.verify();
    }

    @Test
    void mapsDetail404ToGenericNotFound() {
        server.expect(requestTo(BASE_URL + "/api/products/999"))
                .andExpect(method(GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"Product not found with id: 999\"}"));

        ProductServiceClient.ProductNotFoundException exception = assertThrows(
                ProductServiceClient.ProductNotFoundException.class,
                () -> client.getProductDetails(999));

        assertEquals("Product not found.", exception.getMessage());
        server.verify();
    }

    @Test
    void hidesUnauthorizedForbiddenAndUnexpectedDownstreamBodies() {
        List<HttpStatus> statuses = List.of(
                HttpStatus.UNAUTHORIZED,
                HttpStatus.FORBIDDEN,
                HttpStatus.INTERNAL_SERVER_ERROR);
        for (HttpStatus status : statuses) {
            server.expect(requestTo(BASE_URL + "/api/products"))
                    .andExpect(method(GET))
                    .andRespond(withStatus(status)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body("{\"message\":\"sensitive downstream detail\"}"));
        }

        for (int i = 0; i < statuses.size(); i++) {
            OrderServiceException exception = assertThrows(
                    OrderServiceException.class,
                    client::getAllProducts);
            assertEquals("Product Service request failed.", exception.getMessage());
        }
        server.verify();
    }

    @Test
    void mapsConnectionErrorsToSafeFailure() throws Exception {
        server.expect(requestTo(BASE_URL + "/api/products"))
                .andExpect(method(GET))
                .andRespond(withException(new IOException("private network detail")));

        OrderServiceException exception =
                assertThrows(OrderServiceException.class, client::getAllProducts);

        assertEquals("Product Service request failed.", exception.getMessage());
        server.verify();
    }

    @Test
    void rejectsRequestsWithoutJwtAuthentication() {
        SecurityContextHolder.clearContext();

        OrderServiceException exception =
                assertThrows(OrderServiceException.class, client::getAllProducts);

        assertEquals("Authenticated customer identity is required.", exception.getMessage());
        server.verify();
    }
}
