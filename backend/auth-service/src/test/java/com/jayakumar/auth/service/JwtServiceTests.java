package com.jayakumar.auth.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtServiceTests {

    @Test
    void signsLongSecretsWithHs256() {
        String secret = "phase-f-test-secret-that-is-at-least-64-bytes-long-for-algorithm-check";
        JwtService jwtService = new JwtService(secret, 60_000);

        String token = jwtService.generateToken("test-customer", 42L);
        var parsedToken = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token);

        assertEquals("HS256", parsedToken.getHeader().getAlgorithm());
        assertEquals(42L, ((Number) parsedToken.getPayload().get("customerId")).longValue());
    }
}
