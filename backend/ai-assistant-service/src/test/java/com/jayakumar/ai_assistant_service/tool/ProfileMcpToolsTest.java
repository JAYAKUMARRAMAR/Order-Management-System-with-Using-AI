package com.jayakumar.ai_assistant_service.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.List;

import com.jayakumar.ai_assistant_service.client.AuthServiceClient;
import com.jayakumar.ai_assistant_service.dto.CustomerProfileResponse;
import com.jayakumar.ai_assistant_service.exception.CustomerIdentityException;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import com.jayakumar.ai_assistant_service.service.CustomerIdentityService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class ProfileMcpToolsTest {

    private final CustomerIdentityService customerIdentityService =
            mock(CustomerIdentityService.class);
    private final AuthServiceClient authServiceClient =
            mock(AuthServiceClient.class);
    private final ProfileMcpTools tools =
            new ProfileMcpTools(customerIdentityService, authServiceClient);

    @BeforeEach
    void setAuthenticatedJwt() {
        Jwt jwt = Jwt.withTokenValue("unit-test-token")
                .header("alg", "HS256")
                .claim("customerId", 42L)
                .build();
        SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        when(customerIdentityService.getAuthenticatedCustomerId()).thenReturn(42L);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getMyProfileReturnsAuthenticatedCustomersProfile() {
        CustomerProfileResponse profile =
                new CustomerProfileResponse(
                        42L,
                        "customer",
                        "customer@example.test",
                        true);
        when(authServiceClient.getCustomerProfile(42L)).thenReturn(profile);

        CustomerProfileResponse response = tools.getMyProfile();

        assertEquals(profile, response);
        verify(customerIdentityService).getAuthenticatedCustomerId();
        verify(authServiceClient).getCustomerProfile(42L);
    }

    @Test
    void missingCustomerReturnsSafeFailure() {
        when(authServiceClient.getCustomerProfile(42L))
                .thenThrow(new AuthServiceClient.CustomerNotFoundException(
                        "private downstream detail"));

        OrderServiceException exception =
                assertThrows(OrderServiceException.class, tools::getMyProfile);

        assertEquals("Customer profile not found.", exception.getMessage());
    }

    @Test
    void unverifiedCustomerReturnsSafeFailure() {
        when(authServiceClient.getCustomerProfile(42L))
                .thenThrow(new AuthServiceClient.EmailNotVerifiedException(
                        "private downstream detail"));

        OrderServiceException exception =
                assertThrows(OrderServiceException.class, tools::getMyProfile);

        assertEquals("Customer email is not verified.", exception.getMessage());
    }

    @Test
    void downstreamFailureReturnsSafeFailure() {
        when(authServiceClient.getCustomerProfile(42L))
                .thenThrow(new OrderServiceException("Auth Service request failed."));

        OrderServiceException exception =
                assertThrows(OrderServiceException.class, tools::getMyProfile);

        assertEquals("Auth Service request failed.", exception.getMessage());
    }

    @Test
    void missingAuthenticationReturnsSafeFailure() {
        doThrow(new IllegalStateException("missing authentication"))
                .when(customerIdentityService).getAuthenticatedCustomerId();

        OrderServiceException exception =
                assertThrows(OrderServiceException.class, tools::getMyProfile);

        assertEquals("Authenticated customer identity is required.", exception.getMessage());
    }

    @Test
    void invalidCustomerIdentityReturnsSafeFailure() {
        doThrow(new CustomerIdentityException("invalid customer claim"))
                .when(customerIdentityService).getAuthenticatedCustomerId();

        OrderServiceException exception =
                assertThrows(OrderServiceException.class, tools::getMyProfile);

        assertEquals("Authenticated customer identity is required.", exception.getMessage());
    }

    @Test
    void toolIsReadOnlyAndHasNoArguments() throws NoSuchMethodException {
        Method method = ProfileMcpTools.class.getMethod("getMyProfile");
        McpTool.McpAnnotations annotations =
                method.getAnnotation(McpTool.class).annotations();

        assertEquals("get_my_profile", method.getAnnotation(McpTool.class).name());
        assertEquals(0, method.getParameterCount());
        assertTrue(annotations.readOnlyHint());
        assertFalse(annotations.destructiveHint());
        assertTrue(annotations.idempotentHint());
        assertTrue(annotations.openWorldHint());
    }
}
