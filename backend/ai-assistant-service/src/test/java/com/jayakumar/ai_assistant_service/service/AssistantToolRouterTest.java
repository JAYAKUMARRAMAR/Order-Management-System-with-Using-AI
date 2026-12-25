package com.jayakumar.ai_assistant_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AssistantToolRouterTest {

    private final AssistantToolRouter router = new AssistantToolRouter();

    @Test
    void routesOrderCountQuestionToMyOrders() {
        AssistantToolRouter.RoutingResult result = router.route(
                "How many orders do I have? List their order IDs, statuses, and total amounts.");

        assertEquals("get_my_orders", result.toolName().orElseThrow());
        assertTrue(result.arguments().isEmpty());
        assertTrue(result.clarificationMessage().isEmpty());
    }

    @Test
    void routesRecentOrdersToMyOrders() {
    for (String message : new String[] {
            "Show my recent orders",
            "List my latest orders",
            "Show my previous orders",
            "Show my recent 5 orders with their order ID, status, total amount, and created date. Display the newest order first.",
            "Display my last 5 orders"
    }) {
        AssistantToolRouter.RoutingResult result = router.route(message);

        assertEquals("get_my_orders", result.toolName().orElseThrow(), message);
        assertTrue(result.arguments().isEmpty(), message);
        assertTrue(result.clarificationMessage().isEmpty(), message);
        }
    }


    @Test
    void routesOrderDetailsWithPositiveId() {
        AssistantToolRouter.RoutingResult result =
                router.route("Show me the complete details of order ID 1.");

        assertEquals("get_order_details", result.toolName().orElseThrow());
        assertEquals(1L, result.arguments().get("orderId"));
        assertTrue(result.clarificationMessage().isEmpty());
    }

    @Test
    void clarifiesMissingZeroAndNegativeOrderIds() {
        for (String message : new String[] {
                "Show me the details of the order",
                "Show me details of order ID 0",
                "Show me details of order ID -1"
        }) {
            AssistantToolRouter.RoutingResult result = router.route(message);

            assertTrue(result.toolName().isEmpty(), message);
            assertTrue(result.arguments().isEmpty(), message);
            assertTrue(result.clarificationMessage().isPresent(), message);
        }
    }

    @Test
    void routesInventoryPolicyQuestionToLlmInsteadOfStockTool() {
        AssistantToolRouter.RoutingResult result = router.route(
                "What happens to reserved inventory when an order is cancelled?");

        assertTrue(result.toolName().isEmpty());
        assertTrue(result.clarificationMessage().isEmpty());
    }

    @Test
    void routesExplicitProductInventoryCheckToStockTool() {
        AssistantToolRouter.RoutingResult result =
                router.route("Check inventory for product ID 10.");

        assertEquals("get_product_stock", result.toolName().orElseThrow());
        assertEquals(10L, result.arguments().get("productId"));
    }

    @Test
    void routesGeneralProductAvailabilityQuestionToLlm() {
        AssistantToolRouter.RoutingResult result = router.route(
                "What information does OMS provide about product availability?");

        assertTrue(result.toolName().isEmpty());
        assertTrue(result.arguments().isEmpty());
        assertTrue(result.clarificationMessage().isEmpty());
    }

    @Test
    void routesGeneralInventoryKnowledgeQuestionToLlm() {
        AssistantToolRouter.RoutingResult result = router.route(
                "According to my uploaded documents, what information does the "
                        + "Order Management System provide about order tracking and inventory?");

        assertTrue(result.toolName().isEmpty());
        assertTrue(result.arguments().isEmpty());
        assertTrue(result.clarificationMessage().isEmpty());
    }

    @Test
    void routesAvailableProductsQuestionToGetAllProducts() {
        AssistantToolRouter.RoutingResult result =
                router.route("What products are available?");

        assertEquals("get_all_products", result.toolName().orElseThrow());
    }

    @Test
    void routesStockAvailabilityWithoutQuantityToStockTool() {
        AssistantToolRouter.RoutingResult result =
                router.route("Check stock availability of product 1.");

        assertEquals("get_product_stock", result.toolName().orElseThrow());
        assertEquals(1L, result.arguments().get("productId"));
    }

    @Test
    void routesQuantityBasedAvailabilityToAvailabilityTool() {
        AssistantToolRouter.RoutingResult result =
                router.route("Check availability of 5 units for product 1.");

        assertEquals("check_product_availability", result.toolName().orElseThrow());
        assertEquals(1L, result.arguments().get("productId"));
        assertEquals(5, result.arguments().get("quantity"));
    }

    @Test
    void routesExactOrderDetailsPromptToOrderDetailsTool() {
        AssistantToolRouter.RoutingResult result =
                router.route("Show order 4 details.");

        assertEquals("get_order_details", result.toolName().orElseThrow());
        assertEquals(4L, result.arguments().get("orderId"));
    }
}
