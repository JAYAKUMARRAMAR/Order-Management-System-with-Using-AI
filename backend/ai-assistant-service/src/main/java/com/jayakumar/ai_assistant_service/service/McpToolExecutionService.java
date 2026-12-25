package com.jayakumar.ai_assistant_service.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.jayakumar.ai_assistant_service.client.PerRequestMcpClientFactory;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.schema.JsonSchemaValidator;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class McpToolExecutionService {

    private static final Logger log =
        LoggerFactory.getLogger(McpToolExecutionService.class);
    private static final Set<String> ALLOWED_TOOL_NAMES = Set.of(
            "mcp_health",
            "get_my_profile",
            "get_my_orders",
            "get_order_details",
            "get_all_products",
            "get_product",
            "get_product_details",
            "search_products",
            "get_inventory",
            "get_product_stock",
            "check_product_availability");

    private static final TypeReference<Map<String, Object>> ARGUMENTS_TYPE =
            new TypeReference<>() {};

    private final PerRequestMcpClientFactory mcpClientFactory;
    private final ObjectMapper objectMapper;

    public McpToolExecutionService(
            PerRequestMcpClientFactory mcpClientFactory,
            ObjectMapper objectMapper) {
        this.mcpClientFactory = mcpClientFactory;
        this.objectMapper = objectMapper;
    }

    public List<McpSchema.Tool> listAvailableTools() {
        try {
            return mcpClientFactory.execute(McpToolExecutionService::listAllTools);
        } catch (RuntimeException exception) {
            log.error("MCP tools list failed", exception);
            throw new IllegalStateException("MCP tools list failed.", exception);
        }

    }

    public McpSchema.CallToolResult executeTool(
            String toolName,
            String jsonArguments) {
        validateToolName(toolName);
        Map<String, Object> arguments = parseArguments(jsonArguments);

        try {
            return mcpClientFactory.execute(client -> {
                McpSchema.Tool tool = findTool(client, toolName);
                validateArguments(tool, arguments);

                McpSchema.CallToolRequest request =
                        McpSchema.CallToolRequest.builder(toolName)
                                .arguments(arguments)
                                .build();
                McpSchema.CallToolResult result = client.callTool(request);
                if (result == null || Boolean.TRUE.equals(result.isError())) {
                    throw new IllegalStateException("MCP tool execution failed.");
                }
                return result;
            });
        } catch (ToolInputException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            log.error("MCP tool execution failed: tool={}", toolName, exception);
            throw new IllegalStateException("MCP tool execution failed.", exception);
        }
    }

    private static void validateToolName(String toolName) {
        if (toolName == null || toolName.isBlank()) {
            throw new IllegalArgumentException("MCP tool name is required.");
        }
        if (!ALLOWED_TOOL_NAMES.contains(toolName)) {
            throw new IllegalArgumentException("Unknown MCP tool.");
        }
    }

    private Map<String, Object> parseArguments(String jsonArguments) {
        if (jsonArguments == null || jsonArguments.isBlank()) {
            throw new ToolInputException(
                    "MCP tool arguments must be a JSON object.");
        }
        try {
            Map<String, Object> arguments =
                    objectMapper.readValue(jsonArguments, ARGUMENTS_TYPE);
            if (arguments == null) {
                throw new ToolInputException(
                        "MCP tool arguments must be a JSON object.");
            }
            return arguments;
        } catch (JacksonException exception) {
            throw new ToolInputException(
                    "MCP tool arguments must be a valid JSON object.");
        }
    }

    private static McpSchema.Tool findTool(
            McpSyncClient client,
            String toolName) {
        return listAllTools(client).stream()
                .filter(tool -> toolName.equals(tool.name()))
                .findFirst()
                .orElseThrow(() ->
                        new ToolInputException("Unknown MCP tool."));
    }

    private static List<McpSchema.Tool> listAllTools(McpSyncClient client) {
        List<McpSchema.Tool> tools = new ArrayList<>();
        Set<String> seenCursors = new HashSet<>();
        String cursor = null;

        while (true) {
            McpSchema.ListToolsResult result =
                    cursor == null ? client.listTools() : client.listTools(cursor);
            if (result == null || result.tools() == null) {
                throw new IllegalStateException("MCP tools list failed.");
            }
            tools.addAll(result.tools());

            String nextCursor = result.nextCursor();
            if (nextCursor == null || nextCursor.isBlank()) {
                return List.copyOf(tools);
            }
            if (!seenCursors.add(nextCursor)) {
                throw new IllegalStateException("MCP tools list failed.");
            }
            cursor = nextCursor;
        }
    }

    private static void validateArguments(
            McpSchema.Tool tool,
            Map<String, Object> arguments) {
        if (tool.inputSchema() == null) {
            throw new ToolInputException("MCP tool arguments are invalid.");
        }

        JsonSchemaValidator.ValidationResponse validation =
                McpJsonDefaults.getSchemaValidator()
                        .validate(tool.inputSchema(), arguments);
        if (validation == null || !validation.valid()) {
            throw new ToolInputException("MCP tool arguments are invalid.");
        }
    }

    private static final class ToolInputException extends IllegalArgumentException {

        private ToolInputException(String message) {
            super(message);
        }
    }
}
