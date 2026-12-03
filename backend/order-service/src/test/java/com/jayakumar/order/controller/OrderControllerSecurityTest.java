package com.jayakumar.order.controller;

import com.jayakumar.order.config.OrderSecurityConfig;
import com.jayakumar.order.dto.OrderResponse;
import com.jayakumar.order.entity.OrderStatus;
import com.jayakumar.order.exception.OrderNotFoundException;
import com.jayakumar.order.service.OrderService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "jwt.secret=phase-f-test-secret-with-at-least-32-bytes",
        "spring.datasource.url=jdbc:h2:mem:order_security_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class OrderControllerSecurityTest {

    private static final String TEST_SECRET = "phase-f-test-secret-with-at-least-32-bytes";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @Test
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .header("Authorization", bearerToken(TEST_SECRET, 27L,
                                Instant.now().minusSeconds(120), Instant.now().minusSeconds(60))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .header("Authorization", bearerToken(
                                "different-secret-with-at-least-32-characters",
                                27L,
                                Instant.now().minusSeconds(30),
                                Instant.now().plusSeconds(120))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMissingCustomerIdClaim() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .header("Authorization", bearerToken(TEST_SECRET, null,
                                Instant.now().minusSeconds(30), Instant.now().plusSeconds(120))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsNonPositiveCustomerIdClaim() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .header("Authorization", bearerToken(TEST_SECRET, 0L,
                                Instant.now().minusSeconds(30), Instant.now().plusSeconds(120))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsNonNumericCustomerIdClaim() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .header("Authorization", bearerTokenWithClaim(TEST_SECRET, "27")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsHs256ForLongSecret() {
        String secret = "phase-f-test-secret-that-is-at-least-48-bytes-long";
        JwtDecoder decoder = new OrderSecurityConfig().jwtDecoder(secret);
        String token = bearerToken(secret, 27L,
                Instant.now().minusSeconds(30), Instant.now().plusSeconds(120),
                MacAlgorithm.HS256).substring("Bearer ".length());

        org.junit.jupiter.api.Assertions.assertEquals(27L,
                ((Number) decoder.decode(token).getClaim("customerId")).longValue());
    }

    @Test
    void rejectsHs384EvenForLongSecret() {
        String secret = "phase-f-test-secret-that-is-at-least-48-bytes-long";
        JwtDecoder decoder = new OrderSecurityConfig().jwtDecoder(secret);
        String token = bearerToken(secret, 27L,
                Instant.now().minusSeconds(30), Instant.now().plusSeconds(120),
                MacAlgorithm.HS384).substring("Bearer ".length());

        org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.security.oauth2.jwt.JwtException.class,
                () -> decoder.decode(token));
    }

    @Test
    void createsOrderForJwtCustomerAndIgnoresForgedBodyCustomerId() throws Exception {
        when(orderService.createOrder(eq(27L), any()))
                .thenReturn(new OrderResponse(9L, 27L, OrderStatus.CONFIRMED,
                        BigDecimal.TEN, LocalDateTime.now(), List.of()));

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearerToken(TEST_SECRET, 27L,
                                Instant.now().minusSeconds(30), Instant.now().plusSeconds(120)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": 999,
                                  "items": [{"productId": 4, "quantity": 1}]
                                }
                                """))
                .andExpect(status().isCreated());

        verify(orderService).createOrder(eq(27L), any());
    }

    @Test
    void authenticatedCustomerReceivesNotFoundForAnotherCustomersOrder() throws Exception {
        when(orderService.getOrderById(27L, 9L))
                .thenThrow(new OrderNotFoundException("Order not found with id: 9"));

        mockMvc.perform(get("/api/orders/9")
                        .header("Authorization", bearerToken(TEST_SECRET, 27L,
                                Instant.now().minusSeconds(30), Instant.now().plusSeconds(120))))
                .andExpect(status().isNotFound());
    }

    @Test
    void authenticatedCustomerCannotCancelAnotherCustomersOrder() throws Exception {
        org.mockito.Mockito.doThrow(new OrderNotFoundException("Order not found with id: 9"))
                .when(orderService).cancelOrder(27L, 9L);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/orders/9/cancel")
                        .header("Authorization", bearerToken(TEST_SECRET, 27L,
                                Instant.now().minusSeconds(30), Instant.now().plusSeconds(120))))
                .andExpect(status().isNotFound());
    }

    private static String bearerToken(
            String secret,
            Long customerId,
            Instant issuedAt,
            Instant expiresAt) {
        return bearerToken(secret, customerId, issuedAt, expiresAt, MacAlgorithm.HS256);
    }

    private static String bearerToken(
            String secret,
            Long customerId,
            Instant issuedAt,
            Instant expiresAt,
            MacAlgorithm algorithm) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject("customer")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt);
        if (customerId != null) {
            claims.claim("customerId", customerId);
        }

        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), hmacName(algorithm))));
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(algorithm).build(),
                claims.build())).getTokenValue();
    }

    private static String bearerTokenWithClaim(String secret, Object customerId) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("customer")
                .issuedAt(Instant.now().minusSeconds(30))
                .expiresAt(Instant.now().plusSeconds(120))
                .claim("customerId", customerId)
                .build();
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static String hmacName(MacAlgorithm algorithm) {
        if (MacAlgorithm.HS512.equals(algorithm)) {
            return "HmacSHA512";
        }
        if (MacAlgorithm.HS384.equals(algorithm)) {
            return "HmacSHA384";
        }
        if (MacAlgorithm.HS256.equals(algorithm)) {
            return "HmacSHA256";
        }
        throw new IllegalArgumentException("Unsupported JWT MAC algorithm");
    }
}
