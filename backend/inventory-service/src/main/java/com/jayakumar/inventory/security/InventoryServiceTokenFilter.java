package com.jayakumar.inventory.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class InventoryServiceTokenFilter extends OncePerRequestFilter {

    private static final String SERVICE_TOKEN_HEADER = "X-Service-Token";

    private final byte[] expectedToken;

    public InventoryServiceTokenFilter(
            @Value("${inventory.service.token}") String configuredToken) {
        if (configuredToken == null || configuredToken.isBlank()) {
            throw new IllegalStateException(
                    "inventory.service.token must be configured");
        }
        this.expectedToken = configuredToken.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI()
                .substring(request.getContextPath().length());
        String method = request.getMethod();

        return !(("POST".equals(method) && "/api/inventory".equals(path))
                || (("PUT".equals(method) || "DELETE".equals(method))
                        && path.startsWith("/api/inventory/")));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String providedToken = request.getHeader(SERVICE_TOKEN_HEADER);
        if (providedToken == null) {
            filterChain.doFilter(request, response);
            return;
        }

        if (!MessageDigest.isEqual(
                expectedToken,
                providedToken.getBytes(StandardCharsets.UTF_8))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"message\":\"Unauthorized\"}");
            return;
        }

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        "inventory-service",
                        null,
                        AuthorityUtils.createAuthorityList("ROLE_SERVICE")));
        filterChain.doFilter(request, response);
    }
}
