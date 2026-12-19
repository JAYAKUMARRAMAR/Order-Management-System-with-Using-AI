package com.jayakumar.ai_assistant_service.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class AgentToolPlanParserTest {

    private AgentToolPlanParser parser;

    @BeforeEach
    void setUp() {
        parser = new AgentToolPlanParser(JsonMapper.builder().build());
    }

    @Test
    void parsesMultipleAllowedToolCalls() {
        String json = """
                {
                  "toolCalls": [
                    {"toolName": "get_my_orders", "arguments": {}},
                    {"toolName": "get_product_stock", "arguments": {"productId": 1}}
                  ]
                }
                """;

        List<AgentToolPlanParser.ToolCall> result = parser.parse(json);

        assertEquals(2, result.size());
        assertEquals("get_my_orders", result.get(0).toolName());
        assertEquals("get_product_stock", result.get(1).toolName());
        assertEquals(1, result.get(1).arguments().get("productId"));
    }

    @Test
    void rejectsUnsupportedTool() {
        String json = """
                {
                  "toolCalls": [
                    {"toolName": "delete_order", "arguments": {"orderId": 1}}
                  ]
                }
                """;

        assertThrows(IllegalArgumentException.class,
                () -> parser.parse(json));
    }

    @Test
    void rejectsCustomerIdArgument() {
        String json = """
                {
                  "toolCalls": [
                    {"toolName": "get_my_orders", "arguments": {"customerId": 15}}
                  ]
                }
                """;

        assertThrows(IllegalArgumentException.class,
                () -> parser.parse(json));
    }

    @Test
    void rejectsMoreThanThreeToolCalls() {
        String json = """
                {
                  "toolCalls": [
                    {"toolName": "get_my_orders", "arguments": {}},
                    {"toolName": "get_my_profile", "arguments": {}},
                    {"toolName": "get_all_products", "arguments": {}},
                    {"toolName": "get_inventory", "arguments": {}}
                  ]
                }
                """;

        assertThrows(IllegalArgumentException.class,
                () -> parser.parse(json));
    }

    @Test
    void rejectsMissingToolCalls() {
        assertThrows(IllegalArgumentException.class,
                () -> parser.parse("{}"));
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(IllegalArgumentException.class,
                () -> parser.parse("{ invalid json"));
    }

    @Test
    void acceptsEmptyArrayWhenNoToolsAreRequired() {
        List<AgentToolPlanParser.ToolCall> result = parser.parse("[]");

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void rejectsEmptyResponse() {
        assertThrows(IllegalArgumentException.class,
                () -> parser.parse(" "));
    }
}
