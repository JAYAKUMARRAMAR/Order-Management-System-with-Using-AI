package com.jayakumar.ai_assistant_service.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.List;

import com.jayakumar.ai_assistant_service.client.InventoryServiceClient;
import com.jayakumar.ai_assistant_service.dto.InventoryAvailabilityResponse;
import com.jayakumar.ai_assistant_service.dto.InventoryStockDetailsResponse;
import com.jayakumar.ai_assistant_service.dto.InventoryStockResponse;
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

class InventoryMcpToolsTest {

    private final CustomerIdentityService customerIdentityService =
            mock(CustomerIdentityService.class);
    private final InventoryServiceClient inventoryServiceClient =
            mock(InventoryServiceClient.class);
    private final InventoryMcpTools tools =
            new InventoryMcpTools(customerIdentityService, inventoryServiceClient);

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
    void getProductStockReturnsStock() {
        InventoryStockResponse stock = new InventoryStockResponse(10L, 12, 3);
        when(inventoryServiceClient.getProductStock(10L)).thenReturn(stock);

        InventoryStockDetailsResponse response = tools.getProductStock(10L);

        assertTrue(response.found());
        assertEquals("Product stock retrieved.", response.message());
        assertEquals(stock, response.stock());
        verify(inventoryServiceClient).getProductStock(10L);
    }

    @Test
    void getInventoryReturnsStock() {
        InventoryStockResponse stock = new InventoryStockResponse(10L, 12, 3);
        when(inventoryServiceClient.getProductStock(10L)).thenReturn(stock);

        InventoryStockDetailsResponse response = tools.getInventory(10L);

        assertTrue(response.found());
        assertEquals("Inventory details retrieved.", response.message());
        assertEquals(stock, response.stock());
        verify(inventoryServiceClient).getProductStock(10L);
    }

    @Test
    void availabilityIsTrueWhenEnoughStockExists() {
        when(inventoryServiceClient.getProductStock(10L))
                .thenReturn(new InventoryStockResponse(10L, 12, 3));

        InventoryAvailabilityResponse response =
                tools.checkProductAvailability(10L, 12);

        assertTrue(response.found());
        assertTrue(response.available());
        assertEquals(12, response.availableQuantity());
        assertEquals(12, response.requestedQuantity());
    }

    @Test
    void availabilityIsFalseWhenNotEnoughStockExists() {
        when(inventoryServiceClient.getProductStock(10L))
                .thenReturn(new InventoryStockResponse(10L, 5, 3));

        InventoryAvailabilityResponse response =
                tools.checkProductAvailability(10L, 6);

        assertTrue(response.found());
        assertFalse(response.available());
        assertEquals(5, response.availableQuantity());
        assertEquals(6, response.requestedQuantity());
    }

    @Test
    void invalidProductIdIsRejectedWithoutCallingInventoryService() {
        assertThrows(IllegalArgumentException.class, () -> tools.getProductStock(0));
        assertThrows(IllegalArgumentException.class, () -> tools.getProductStock(-1));
        assertThrows(IllegalArgumentException.class, () -> tools.getInventory(0));
        assertThrows(IllegalArgumentException.class, () -> tools.getInventory(-1));
        assertThrows(
                IllegalArgumentException.class,
                () -> tools.checkProductAvailability(0, 1));

        verify(inventoryServiceClient, never())
                .getProductStock(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void invalidQuantityIsRejectedWithoutCallingInventoryService() {
        assertThrows(
                IllegalArgumentException.class,
                () -> tools.checkProductAvailability(10L, 0));
        assertThrows(
                IllegalArgumentException.class,
                () -> tools.checkProductAvailability(10L, -1));

        verify(inventoryServiceClient, never())
                .getProductStock(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void inventoryNotFoundReturnsGenericResponse() {
        when(inventoryServiceClient.getProductStock(999L))
                .thenThrow(new InventoryServiceClient.InventoryNotFoundException(
                        "private downstream detail"));

        InventoryStockDetailsResponse stockResponse = tools.getProductStock(999L);
        InventoryAvailabilityResponse availabilityResponse =
                tools.checkProductAvailability(999L, 1);

        assertFalse(stockResponse.found());
        assertEquals("Inventory not found.", stockResponse.message());
        assertEquals(null, stockResponse.stock());
        assertFalse(availabilityResponse.found());
        assertEquals("Inventory not found.", availabilityResponse.message());
        assertEquals(0, availabilityResponse.availableQuantity());
        assertFalse(availabilityResponse.available());
    }

    @Test
    void getInventoryReturnsGenericNotFoundResponse() {
        when(inventoryServiceClient.getProductStock(999L))
                .thenThrow(new InventoryServiceClient.InventoryNotFoundException(
                        "private downstream detail"));

        InventoryStockDetailsResponse response = tools.getInventory(999L);

        assertFalse(response.found());
        assertEquals("Inventory not found.", response.message());
        assertEquals(null, response.stock());
        assertFalse(response.message().contains("private downstream detail"));
    }

    @Test
    void getInventoryReturnsSafeDownstreamFailureResponse() {
        when(inventoryServiceClient.getProductStock(10L))
                .thenThrow(new OrderServiceException("private downstream detail"));

        InventoryStockDetailsResponse response = tools.getInventory(10L);

        assertFalse(response.found());
        assertEquals("Inventory Service request failed.", response.message());
        assertEquals(null, response.stock());
        assertFalse(response.message().contains("private downstream detail"));
    }

    @Test
    void missingAuthenticationIsRejected() {
        doThrow(new IllegalStateException("missing authentication"))
                .when(customerIdentityService).getAuthenticatedCustomerId();

        assertThrows(OrderServiceException.class, () -> tools.getProductStock(10L));
        assertThrows(OrderServiceException.class, () -> tools.getInventory(10L));

        doThrow(new CustomerIdentityException("invalid customer claim"))
                .when(customerIdentityService).getAuthenticatedCustomerId();
        assertThrows(
                OrderServiceException.class,
                () -> tools.checkProductAvailability(10L, 1));

        verify(inventoryServiceClient, never())
                .getProductStock(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void toolsAreReadOnlyAndExposeNoCustomerIdParameter() throws NoSuchMethodException {
        Method getProductStock =
                InventoryMcpTools.class.getMethod("getProductStock", long.class);
        Method getInventory =
                InventoryMcpTools.class.getMethod("getInventory", long.class);
        Method checkProductAvailability = InventoryMcpTools.class.getMethod(
                "checkProductAvailability",
                long.class,
                int.class);

        assertReadOnly(getProductStock);
        assertReadOnly(getInventory);
        assertReadOnly(checkProductAvailability);

        assertEquals(1, getProductStock.getParameterCount());
        assertTrue(getProductStock.getParameters()[0].isAnnotationPresent(McpToolParam.class));
        assertEquals(1, getInventory.getParameterCount());
        assertTrue(getInventory.getParameters()[0].isAnnotationPresent(McpToolParam.class));
        assertEquals(2, checkProductAvailability.getParameterCount());
        assertFalse(checkProductAvailability.getParameters()[0].getName().equals("customerId"));
    }

    @Test
    void stockAndAvailabilityUseOnlyReadLookup() {
        InventoryStockResponse stock = new InventoryStockResponse(10L, 12, 3);
        when(inventoryServiceClient.getProductStock(10L)).thenReturn(stock);

        tools.getProductStock(10L);
        tools.checkProductAvailability(10L, 5);

        verify(inventoryServiceClient, org.mockito.Mockito.times(2))
                .getProductStock(10L);
    }

    private static void assertReadOnly(Method method) {
        McpTool.McpAnnotations annotations =
                method.getAnnotation(McpTool.class).annotations();
        assertTrue(annotations.readOnlyHint());
        assertFalse(annotations.destructiveHint());
        assertTrue(annotations.idempotentHint());
        assertTrue(annotations.openWorldHint());
    }
}
