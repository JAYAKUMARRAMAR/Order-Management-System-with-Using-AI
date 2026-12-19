package com.jayakumar.ai_assistant_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import com.jayakumar.ai_assistant_service.client.OllamaClient;
import com.jayakumar.ai_assistant_service.dto.OllamaChatResponse;
import com.jayakumar.ai_assistant_service.dto.OllamaMessage;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class AgentPlannerServiceTest {

    @Mock
    private McpToolExecutionService mcpToolExecutionService;

    @Mock
    private OllamaClient ollamaClient;

    private AgentPlannerService service;

    @BeforeEach
    void setUp() {
        service = new AgentPlannerService(
                mcpToolExecutionService,
                ollamaClient,
                new AgentToolPlanParser(JsonMapper.builder().build()),
                JsonMapper.builder().build());
    }

    @Test
    void selectsMultipleToolsUsingActualMcpDefinitions() {
        when(mcpToolExecutionService.listAvailableTools()).thenReturn(List.of(
                tool("get_my_orders", "Returns authenticated customer's orders."),
                tool("get_product_stock", "Returns current stock for a product.")));

        when(ollamaClient.chat(anyList())).thenReturn(response("""
                {
                  "toolCalls": [
                    {"toolName": "get_my_orders", "arguments": {}},
                    {"toolName": "get_product_stock", "arguments": {"productId": 1}}
                  ]
                }
                """));

        List<AgentToolPlanParser.ToolCall> result =
                service.plan("Show my orders and check product 1 stock.");

        assertEquals(2, result.size());
        assertEquals("get_my_orders", result.get(0).toolName());
        assertEquals("get_product_stock", result.get(1).toolName());
        assertEquals(1, result.get(1).arguments().get("productId"));

        ArgumentCaptor<List<OllamaMessage>> captor =
                ArgumentCaptor.forClass(List.class);
        verify(ollamaClient).chat(captor.capture());

        String prompt = captor.getValue().get(0).content();
        assertTrue(prompt.contains("get_my_orders"));
        assertTrue(prompt.contains("get_product_stock"));
        assertTrue(prompt.contains("authenticated customer's orders"));
        assertTrue(prompt.contains("inputSchema"));
        assertTrue(captor.getValue().get(1).content()
                .contains("Show my orders"));
    }

    @Test
    void returnsEmptyPlanWhenNoMcpToolsAreAvailable() {
        when(mcpToolExecutionService.listAvailableTools()).thenReturn(List.of());

        List<AgentToolPlanParser.ToolCall> result =
                service.plan("Explain what an order management system is.");

        assertTrue(result.isEmpty());
        verify(ollamaClient, never()).chat(anyList());
    }

    @Test
    void rejectsInvalidPlannerJson() {
        when(mcpToolExecutionService.listAvailableTools()).thenReturn(
                List.of(tool("get_my_orders", "Returns customer orders.")));

        when(ollamaClient.chat(anyList()))
                .thenReturn(response("This is not valid JSON"));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.plan("Show my orders."));
    }

    @Test
    void rejectsBlankUserMessageBeforeCallingDependencies() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.plan(" "));

        verify(mcpToolExecutionService, never()).listAvailableTools();
        verify(ollamaClient, never()).chat(anyList());
    }

    private static McpSchema.Tool tool(String name, String description) {
        return new McpSchema.Tool(
                name,
                null,
                description,
                Map.of(
                        "type", "object",
                        "properties", Map.of()),
                null,
                null,
                null);
    }

    private static OllamaChatResponse response(String content) {
        return new OllamaChatResponse(
                "qwen3:1.7b",
                new OllamaMessage("assistant", content),
                true);
    }
}