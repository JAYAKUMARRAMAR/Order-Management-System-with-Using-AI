package com.jayakumar.inventory.config;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.jayakumar.inventory.security.InventoryServiceTokenFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public JwtDecoder jwtDecoder(@Value("${jwt.secret}") String secret) {
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must be at least 32 bytes for HS256");
        }

        SecretKey secretKey = new SecretKeySpec(secretBytes, "HmacSHA256");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        OAuth2TokenValidator<Jwt> customerIdValidator = jwt ->
                isValidCustomerId(jwt.getClaims().get("customerId"))
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(new OAuth2Error(
                                "invalid_token",
                                "The customerId claim must be a positive integer",
                                null));

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(),
                customerIdValidator));
        return decoder;
    }

    @Bean
    public FilterRegistrationBean<InventoryServiceTokenFilter>
            inventoryServiceTokenFilterRegistration(
                    InventoryServiceTokenFilter serviceTokenFilter) {
        FilterRegistrationBean<InventoryServiceTokenFilter> registration =
                new FilterRegistrationBean<>();
        registration.setFilter(serviceTokenFilter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            InventoryServiceTokenFilter serviceTokenFilter) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/inventory", "/api/inventory/**")
                        .authenticated()
                        .requestMatchers("/api/inventory", "/api/inventory/**")
                        .hasRole("SERVICE")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(Customizer.withDefaults()))
                .addFilterAfter(
                        serviceTokenFilter,
                        BearerTokenAuthenticationFilter.class)
                .build();
    }

    private static boolean isValidCustomerId(Object claim) {
        if (!(claim instanceof Number)) {
            return false;
        }
        if (claim instanceof Float || claim instanceof Double) {
            return false;
        }
        if (claim instanceof BigDecimal decimal && decimal.scale() > 0) {
            return false;
        }
        try {
            return new BigDecimal(claim.toString()).longValueExact() > 0;
        } catch (NumberFormatException | ArithmeticException exception) {
            return false;
        }
    }
}
