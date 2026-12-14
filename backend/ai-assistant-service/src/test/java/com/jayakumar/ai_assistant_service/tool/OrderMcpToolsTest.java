package com.jayakumar.ai_assistant_service.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import com.jayakumar.ai_assistant_service.client.OrderServiceClient;
import com.jayakumar.ai_assistant_service.dto.OrderDetailsResponse;
import com.jayakumar.ai_assistant_service.dto.OrderResponse;
import com.jayakumar.ai_assistant_service.dto.OrdersResponse;
import com.jayakumar.ai_assistant_service.exception.CustomerIdentityException;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import com.jayakumar.ai_assistant_service.service.CustomerIdentityService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class OrderMcpToolsTest {

    private final CustomerIdentityService customerIdentityService =
            mock(CustomerIdentityService.class);
    private final OrderServiceClient orderServiceClient = mock(OrderServiceClient.class);
    private final OrderMcpTools tools =
            new OrderMcpTools(customerIdentityService, orderServiceClient);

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
    void getMyOrdersReturnsAuthenticatedCustomersOrders() {
        List<OrderResponse> orders = List.of(order(123L));
        when(orderServiceClient.getMyOrders()).thenReturn(orders);

        OrdersResponse response = tools.getMyOrders();

        assertEquals(orders, response.orders());
        verify(customerIdentityService).getAuthenticatedCustomerId();
        verify(orderServiceClient).getMyOrders();
    }

    @Test
    void getOrderDetailsReturnsRequestedOrder() {
        OrderResponse order = order(123L);
        when(orderServiceClient.getOrderDetails(123L)).thenReturn(order);

        OrderDetailsResponse response = tools.getOrderDetails(123L);

        assertTrue(response.found());
        assertEquals("Order details retrieved.", response.message());
        assertEquals(order, response.order());
        verify(customerIdentityService).getAuthenticatedCustomerId();
        verify(orderServiceClient).getOrderDetails(123L);
    }

    @Test
    void rejectsNonPositiveOrderIdWithoutCallingOrderService() {
        assertThrows(IllegalArgumentException.class, () -> tools.getOrderDetails(0));
        assertThrows(IllegalArgumentException.class, () -> tools.getOrderDetails(-1));

        verify(orderServiceClient, never()).getOrderDetails(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void rejectsMissingOrInvalidAuthenticatedIdentity() {
        doThrow(new IllegalStateException("missing authentication"))
                .when(customerIdentityService).getAuthenticatedCustomerId();

        assertThrows(OrderServiceException.class, tools::getMyOrders);

        doThrow(new CustomerIdentityException("invalid customer claim"))
                .when(customerIdentityService).getAuthenticatedCustomerId();
        assertThrows(OrderServiceException.class, () -> tools.getOrderDetails(1));

        verify(orderServiceClient, never()).getMyOrders();
        verify(orderServiceClient, never()).getOrderDetails(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void returnsGenericNotFoundWhenOrderServiceHidesMissingOrForeignOrders() {
        when(orderServiceClient.getOrderDetails(999L))
                .thenThrow(new OrderServiceClient.OrderNotFoundException("private downstream detail"));

        OrderDetailsResponse response = tools.getOrderDetails(999L);

        assertFalse(response.found());
        assertEquals("Order not found.", response.message());
        assertEquals(null, response.order());
        assertFalse(response.message().contains("private downstream detail"));
    }

    @Test
    void exposesNoCustomerIdToolParameters() throws NoSuchMethodException {
        Method getMyOrders = OrderMcpTools.class.getMethod("getMyOrders");
        Method getOrderDetails = OrderMcpTools.class.getMethod("getOrderDetails", long.class);

        assertEquals("get_my_orders", getMyOrders.getAnnotation(McpTool.class).name());
        assertEquals(0, getMyOrders.getParameterCount());
        assertReadOnlyHints(getMyOrders, true);
        assertEquals("get_order_details", getOrderDetails.getAnnotation(McpTool.class).name());
        assertEquals(1, getOrderDetails.getParameterCount());
        assertReadOnlyHints(getOrderDetails, true);
        assertTrue(getOrderDetails.getParameters()[0].isAnnotationPresent(McpToolParam.class));
        assertFalse(getOrderDetails.getParameters()[0].getName().equals("customerId"));
    }

    private static void assertReadOnlyHints(Method method, boolean openWorldHint) {
        McpTool.McpAnnotations annotations =
                method.getAnnotation(McpTool.class).annotations();
        assertTrue(annotations.readOnlyHint());
        assertFalse(annotations.destructiveHint());
        assertTrue(annotations.idempotentHint());
        assertEquals(openWorldHint, annotations.openWorldHint());
    }

    private static OrderResponse order(Long id) {
        return new OrderResponse(id, 42L, "CONFIRMED", null, null, List.of());
    }
}
