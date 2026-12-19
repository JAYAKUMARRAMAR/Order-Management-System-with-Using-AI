package com.jayakumar.ai_assistant_service.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.ArrayList;
import java.util.List;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import io.modelcontextprotocol.common.McpTransportContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class PerRequestMcpClientFactoryTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsIsolatedClientsForEachCurrentJwt() {
        McpSyncClient firstClient = mock(McpSyncClient.class);
        McpSyncClient secondClient = mock(McpSyncClient.class);
        CapturingFactory factory =
                new CapturingFactory(List.of(firstClient, secondClient));

        setJwt("first-jwt");
        assertEquals("first", factory.execute(client -> "first"));

        setJwt("second-jwt");
        assertEquals("second", factory.execute(client -> "second"));

        assertEquals(List.of("first-jwt", "second-jwt"), factory.capturedJwtValues);
        verify(firstClient).initialize();
        verify(firstClient).close();
        verify(secondClient).initialize();
        verify(secondClient).close();
    }

    @Test
    void requestCustomizerAddsCurrentJwtToEveryExchange() {
        HttpRequest.Builder requestBuilder = mock(HttpRequest.Builder.class);
        McpSyncHttpClientRequestCustomizer customizer =
                PerRequestMcpClientFactory.requestCustomizer("current-jwt");

        customizer.customize(
                requestBuilder,
                "POST",
                URI.create("http://localhost:8085/mcp"),
                "{}",
                mock(McpTransportContext.class));

        verify(requestBuilder).setHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer current-jwt");
    }

    @Test
    void closesClientWhenOperationFails() {
        McpSyncClient client = mock(McpSyncClient.class);
        CapturingFactory factory = new CapturingFactory(List.of(client));
        setJwt("current-jwt");

        assertThrows(
                IllegalStateException.class,
                () -> factory.execute(currentClient -> {
                    throw new IllegalStateException("operation failed");
                }));

        verify(client).initialize();
        verify(client).close();
    }

    @Test
    void rejectsMissingAuthentication() {
        CapturingFactory factory = new CapturingFactory(List.of());

        assertThrows(
                IllegalStateException.class,
                () -> factory.execute(client -> "unexpected"));

        assertEquals(List.of(), factory.capturedJwtValues);
    }

    @Test
    void rejectsNonJwtAuthentication() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        "user",
                        null,
                        List.of()));
        CapturingFactory factory = new CapturingFactory(List.of());

        assertThrows(
                IllegalStateException.class,
                () -> factory.execute(client -> "unexpected"));

        assertEquals(List.of(), factory.capturedJwtValues);
    }

    private static void setJwt(String tokenValue) {
        Jwt jwt = Jwt.withTokenValue(tokenValue)
                .header("alg", "HS256")
                .claim("customerId", 42L)
                .build();
        SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }

    private static class CapturingFactory extends PerRequestMcpClientFactory {

        private final List<McpSyncClient> clients;
        private final List<String> capturedJwtValues = new ArrayList<>();
        private int nextClient;

        private CapturingFactory(List<McpSyncClient> clients) {
            super("http://localhost:8085");
            this.clients = clients;
        }

        @Override
        McpSyncClient buildClient(String jwt) {
            capturedJwtValues.add(jwt);
            return clients.get(nextClient++);
        }
    }
}
