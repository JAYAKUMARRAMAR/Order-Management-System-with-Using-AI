package com.jayakumar.ai_assistant_service.client;

import java.time.Duration;
import java.util.function.Function;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import java.time.Duration;

@Component
public class PerRequestMcpClientFactory {

    private final String baseUrl;

    public PerRequestMcpClientFactory(
            @Value("${ai-assistant.mcp.base-url:http://localhost:8085}") String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public <T> T execute(Function<McpSyncClient, T> operation) {
        String jwt = currentJwt();
        try (McpSyncClient client = buildClient(jwt)) {
            client.initialize();
            return operation.apply(client);
        }
    }

    McpSyncClient buildClient(String jwt) {
    HttpClientStreamableHttpTransport transport =
            HttpClientStreamableHttpTransport.builder(baseUrl)
                    .endpoint("/mcp")
                    .connectTimeout(Duration.ofSeconds(10))
                    .addHttpRequestCustomizer(requestCustomizer(jwt))
                    .build();

    return McpClient.sync(transport)
            .requestTimeout(Duration.ofSeconds(60))
            .initializationTimeout(Duration.ofSeconds(15))
            .build();
    }

    static McpSyncHttpClientRequestCustomizer requestCustomizer(String jwt) {
        return (requestBuilder, method, uri, body, context) ->
                requestBuilder.setHeader(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + jwt);
    }

    private static String currentJwt() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)
                || !authentication.isAuthenticated()
                || jwtAuthentication.getToken().getTokenValue().isBlank()) {
            throw new IllegalStateException(
                    "An authenticated JWT principal is required");
        }
        return jwtAuthentication.getToken().getTokenValue();
    }
}
