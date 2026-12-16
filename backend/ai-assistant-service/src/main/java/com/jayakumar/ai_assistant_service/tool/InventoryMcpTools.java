package com.jayakumar.ai_assistant_service.tool;

import com.jayakumar.ai_assistant_service.client.InventoryServiceClient;
import com.jayakumar.ai_assistant_service.dto.InventoryAvailabilityResponse;
import com.jayakumar.ai_assistant_service.dto.InventoryStockDetailsResponse;
import com.jayakumar.ai_assistant_service.dto.InventoryStockResponse;
import com.jayakumar.ai_assistant_service.exception.CustomerIdentityException;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import com.jayakumar.ai_assistant_service.service.CustomerIdentityService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
public class InventoryMcpTools {

    private final CustomerIdentityService customerIdentityService;
    private final InventoryServiceClient inventoryServiceClient;

    public InventoryMcpTools(
            CustomerIdentityService customerIdentityService,
            InventoryServiceClient inventoryServiceClient) {
        this.customerIdentityService = customerIdentityService;
        this.inventoryServiceClient = inventoryServiceClient;
    }

    @McpTool(
            name = "get_product_stock",
            description = "Retrieves current stock quantities for a product.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = true))
    public InventoryStockDetailsResponse getProductStock(
            @McpToolParam(
                    description = "The positive integer product ID to retrieve.",
                    required = true) long productId) {
        requireAuthenticatedJwt();
        if (productId <= 0) {
            throw new IllegalArgumentException("productId must be a positive integer.");
        }

        try {
            InventoryStockResponse stock =
                    inventoryServiceClient.getProductStock(productId);
            return new InventoryStockDetailsResponse(
                    true,
                    "Product stock retrieved.",
                    stock);
        } catch (InventoryServiceClient.InventoryNotFoundException exception) {
            return new InventoryStockDetailsResponse(
                    false,
                    "Inventory not found.",
                    null);
        }
    }

    @McpTool(
            name = "get_inventory",
            description = "Retrieves inventory details for a product.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = true))
    public InventoryStockDetailsResponse getInventory(
            @McpToolParam(
                    description = "The positive integer product ID to retrieve.",
                    required = true) long productId) {
        requireAuthenticatedJwt();
        if (productId <= 0) {
            throw new IllegalArgumentException("productId must be a positive integer.");
        }

        try {
            InventoryStockResponse stock =
                    inventoryServiceClient.getProductStock(productId);
            return new InventoryStockDetailsResponse(
                    true,
                    "Inventory details retrieved.",
                    stock);
        } catch (InventoryServiceClient.InventoryNotFoundException exception) {
            return new InventoryStockDetailsResponse(
                    false,
                    "Inventory not found.",
                    null);
        } catch (OrderServiceException exception) {
            return new InventoryStockDetailsResponse(
                    false,
                    "Inventory Service request failed.",
                    null);
        }
    }

    @McpTool(
            name = "check_product_availability",
            description = "Checks whether a requested quantity is available for a product.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = true))
    public InventoryAvailabilityResponse checkProductAvailability(
            @McpToolParam(
                    description = "The positive integer product ID to check.",
                    required = true) long productId,
            @McpToolParam(
                    description = "The positive quantity to check.",
                    required = true) int quantity) {
        requireAuthenticatedJwt();
        if (productId <= 0) {
            throw new IllegalArgumentException("productId must be a positive integer.");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be a positive integer.");
        }

        try {
            InventoryStockResponse stock =
                    inventoryServiceClient.getProductStock(productId);
            boolean available = stock.availableQuantity() >= quantity;
            return new InventoryAvailabilityResponse(
                    true,
                    "Product availability checked.",
                    productId,
                    quantity,
                    available,
                    stock.availableQuantity());
        } catch (InventoryServiceClient.InventoryNotFoundException exception) {
            return new InventoryAvailabilityResponse(
                    false,
                    "Inventory not found.",
                    productId,
                    quantity,
                    false,
                    0);
        }
    }

    private void requireAuthenticatedJwt() {
        try {
            customerIdentityService.getAuthenticatedCustomerId();
        } catch (IllegalStateException | CustomerIdentityException exception) {
            throw new OrderServiceException("Authenticated customer identity is required.");
        }
    }
}
