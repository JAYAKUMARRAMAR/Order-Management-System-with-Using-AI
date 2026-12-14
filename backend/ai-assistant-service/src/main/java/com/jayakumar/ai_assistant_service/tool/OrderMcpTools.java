package com.jayakumar.ai_assistant_service.tool;

import java.util.List;

import com.jayakumar.ai_assistant_service.client.OrderServiceClient;
import com.jayakumar.ai_assistant_service.dto.OrderDetailsResponse;
import com.jayakumar.ai_assistant_service.dto.OrderResponse;
import com.jayakumar.ai_assistant_service.dto.OrdersResponse;
import com.jayakumar.ai_assistant_service.exception.CustomerIdentityException;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import com.jayakumar.ai_assistant_service.service.CustomerIdentityService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
public class OrderMcpTools {

    private final CustomerIdentityService customerIdentityService;
    private final OrderServiceClient orderServiceClient;

    public OrderMcpTools(
            CustomerIdentityService customerIdentityService,
            OrderServiceClient orderServiceClient) {
        this.customerIdentityService = customerIdentityService;
        this.orderServiceClient = orderServiceClient;
    }

    @McpTool(
            name = "get_my_orders",
            description = "Retrieves the authenticated customer's orders.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = true))
    public OrdersResponse getMyOrders() {
        requireAuthenticatedCustomer();
        List<OrderResponse> orders = orderServiceClient.getMyOrders();
        return new OrdersResponse(orders);
    }

    @McpTool(
            name = "get_order_details",
            description = "Retrieves details of one order belonging to the authenticated customer.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = true))
    public OrderDetailsResponse getOrderDetails(
            @McpToolParam(
                    description = "The positive integer ID of the order to retrieve.",
                    required = true) long orderId) {
        requireAuthenticatedCustomer();
        if (orderId <= 0) {
            throw new IllegalArgumentException("orderId must be a positive integer.");
        }

        try {
            OrderResponse order = orderServiceClient.getOrderDetails(orderId);
            return new OrderDetailsResponse(true, "Order details retrieved.", order);
        } catch (OrderServiceClient.OrderNotFoundException exception) {
            return new OrderDetailsResponse(false, "Order not found.", null);
        }
    }

    private void requireAuthenticatedCustomer() {
        try {
            customerIdentityService.getAuthenticatedCustomerId();
        } catch (IllegalStateException | CustomerIdentityException exception) {
            throw new OrderServiceException("Authenticated customer identity is required.");
        }
    }
}
