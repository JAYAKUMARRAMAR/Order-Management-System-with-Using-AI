package com.jayakumar.ai_assistant_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.jayakumar.ai_assistant_service.client.PerRequestMcpClientFactory;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class McpToolExecutionServiceTest {

    private PerRequestMcpClientFactory factory;
    private McpSyncClient client;
    private McpToolExecutionService service;

    @BeforeEach
    void setUp() {
        factory = mock(PerRequestMcpClientFactory.class);
        client = mock(McpSyncClient.class);

        service = new McpToolExecutionService(
                factory,
                JsonMapper.builder().build());

        when(factory.<Object>execute(any()))
                .thenAnswer(invocation -> {
                    Function<McpSyncClient, Object> operation =
                            invocation.getArgument(0);
                    return operation.apply(client);
                });
    }

    @Test
    void executesAllowedToolWithValidArguments() {
        when(client.listTools())
                .thenReturn(new McpSchema.ListToolsResult(
                        List.of(stockTool()), null));

        McpSchema.CallToolResult expected =
                McpSchema.CallToolResult.builder()
                        .addTextContent("Available stock: 10")
                        .isError(false)
                        .build();

        when(client.callTool(any())).thenReturn(expected);

        McpSchema.CallToolResult result =
                service.executeTool(
                        "get_product_stock",
                        """
                        {"productId": 1}
                        """);

        assertSame(expected, result);

        verify(client).callTool(argThat(request ->
                "get_product_stock".equals(request.name())
                        && Integer.valueOf(1).equals(
                                request.arguments().get("productId"))));
    }

    @Test
    void rejectsUnknownToolBeforeConnecting() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.executeTool(
                        "delete_order",
                        "{}"));

        verifyNoInteractions(factory);
    }

    @Test
    void rejectsBlankToolName() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.executeTool(" ", "{}"));

        verifyNoInteractions(factory);
    }

    @Test
    void rejectsInvalidJsonArguments() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.executeTool(
                        "get_my_orders",
                        "{ invalid json"));

        verifyNoInteractions(factory);
    }

    @Test
    void rejectsNullArguments() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.executeTool(
                        "get_my_orders",
                        null));

        verifyNoInteractions(factory);
    }

    @Test
    void rejectsArgumentsThatDoNotMatchToolSchema() {
        when(client.listTools())
                .thenReturn(new McpSchema.ListToolsResult(
                        List.of(stockTool()), null));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.executeTool(
                        "get_product_stock",
                        """
                        {"productId": "invalid"}
                        """));

        verify(client, never()).callTool(any());
    }

    @Test
    void rejectsArgumentsWhenRequiredFieldIsMissing() {
        when(client.listTools())
                .thenReturn(new McpSchema.ListToolsResult(
                        List.of(stockTool()), null));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.executeTool(
                        "get_product_stock",
                        "{}"));

        verify(client, never()).callTool(any());
    }

    @Test
    void handlesMcpErrorResult() {
        when(client.listTools())
                .thenReturn(new McpSchema.ListToolsResult(
                        List.of(stockTool()), null));

        when(client.callTool(any()))
                .thenReturn(McpSchema.CallToolResult.builder()
                        .addTextContent("private error")
                        .isError(true)
                        .build());

        assertThrows(
                IllegalStateException.class,
                () -> service.executeTool(
                        "get_product_stock",
                        """
                        {"productId": 1}
                        """));
    }

    @Test
    void handlesNullMcpResult() {
        when(client.listTools())
                .thenReturn(new McpSchema.ListToolsResult(
                        List.of(stockTool()), null));

        when(client.callTool(any())).thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> service.executeTool(
                        "get_product_stock",
                        """
                        {"productId": 1}
                        """));
    }

    @Test
    void listsToolsAcrossMultiplePages() {
        when(client.listTools())
                .thenReturn(new McpSchema.ListToolsResult(
                        List.of(stockTool()), "next-page"));

        when(client.listTools("next-page"))
                .thenReturn(new McpSchema.ListToolsResult(
                        List.of(profileTool()), null));

        List<McpSchema.Tool> result =
                service.listAvailableTools();

        assertEquals(2, result.size());
        assertEquals("get_product_stock", result.get(0).name());
        assertEquals("get_my_profile", result.get(1).name());

        verify(client).listTools("next-page");
    }

    @Test
    void rejectsRepeatedPaginationCursor() {
        when(client.listTools())
                .thenReturn(new McpSchema.ListToolsResult(
                        List.of(stockTool()), "same"));

        when(client.listTools("same"))
                .thenReturn(new McpSchema.ListToolsResult(
                        List.of(profileTool()), "same"));

        assertThrows(
                IllegalStateException.class,
                () -> service.listAvailableTools());
    }

    private static McpSchema.Tool stockTool() {
        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "productId", Map.of("type", "integer")),
                "required", List.of("productId"));

        return McpSchema.Tool.builder(
                        "get_product_stock", schema)
                .description("Get product stock")
                .build();
    }

    private static McpSchema.Tool profileTool() {
        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of());

        return McpSchema.Tool.builder(
                        "get_my_profile", schema)
                .description("Get current customer profile")
                .build();
    }
}
