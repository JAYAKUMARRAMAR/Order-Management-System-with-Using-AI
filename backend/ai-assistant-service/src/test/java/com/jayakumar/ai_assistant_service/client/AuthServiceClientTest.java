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

import com.jayakumar.ai_assistant_service.dto.CustomerProfileResponse;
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

class AuthServiceClientTest {

    private static final String BASE_URL = "http://localhost:8090";
    private static final String INTERNAL_TOKEN = "auth-service-internal-test-token";
    private static final String CUSTOMER_TOKEN = "customer-jwt-must-not-be-forwarded";

    private MockRestServiceServer server;
    private AuthServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(BASE_URL)
                .defaultHeader(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + INTERNAL_TOKEN);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new AuthServiceClient(builder.build());

        Jwt jwt = Jwt.withTokenValue(CUSTOMER_TOKEN)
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
    void getCustomerProfileUsesInternalTokenInsteadOfCustomerJwt() {
        server.expect(requestTo(BASE_URL + "/internal/customers/42"))
                .andExpect(method(GET))
                .andExpect(header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + INTERNAL_TOKEN))
                .andRespond(withSuccess("""
                        {
                          "customerId": 42,
                          "username": "customer",
                          "email": "customer@example.test",
                          "emailVerified": true
                        }
                        """, MediaType.APPLICATION_JSON));

        CustomerProfileResponse profile = client.getCustomerProfile(42);

        assertEquals(42L, profile.customerId());
        assertEquals("customer", profile.username());
        assertEquals("customer@example.test", profile.email());
        assertEquals(true, profile.emailVerified());
        server.verify();
    }

    @Test
    void maps404ToGenericCustomerNotFound() {
        server.expect(requestTo(BASE_URL + "/internal/customers/999"))
                .andExpect(method(GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        AuthServiceClient.CustomerNotFoundException exception = assertThrows(
                AuthServiceClient.CustomerNotFoundException.class,
                () -> client.getCustomerProfile(999));

        assertEquals("Customer profile not found.", exception.getMessage());
        server.verify();
    }

    @Test
    void maps403ToGenericEmailNotVerified() {
        server.expect(requestTo(BASE_URL + "/internal/customers/42"))
                .andExpect(method(GET))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        AuthServiceClient.EmailNotVerifiedException exception = assertThrows(
                AuthServiceClient.EmailNotVerifiedException.class,
                () -> client.getCustomerProfile(42));

        assertEquals("Customer email is not verified.", exception.getMessage());
        server.verify();
    }

    @Test
    void mapsUnexpectedStatusToSafeFailure() {
        server.expect(requestTo(BASE_URL + "/internal/customers/42"))
                .andExpect(method(GET))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"private downstream detail\"}"));

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> client.getCustomerProfile(42));

        assertEquals("Auth Service request failed.", exception.getMessage());
        server.verify();
    }

    @Test
    void mapsConnectionErrorsToSafeFailure() throws Exception {
        server.expect(requestTo(BASE_URL + "/internal/customers/42"))
                .andExpect(method(GET))
                .andRespond(withException(new IOException("private network detail")));

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> client.getCustomerProfile(42));

        assertEquals("Auth Service request failed.", exception.getMessage());
        server.verify();
    }

    @Test
    void getCustomerProfileDoesNotRequireCustomerJwtAuthentication() {
        SecurityContextHolder.clearContext();
        server.expect(requestTo(BASE_URL + "/internal/customers/42"))
                .andExpect(method(GET))
                .andExpect(header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + INTERNAL_TOKEN))
                .andRespond(withSuccess("""
                        {
                          "customerId": 42,
                          "username": "customer",
                          "email": "customer@example.test",
                          "emailVerified": true
                        }
                        """, MediaType.APPLICATION_JSON));

        CustomerProfileResponse profile = client.getCustomerProfile(42);

        assertEquals(42L, profile.customerId());
        server.verify();
    }
}
