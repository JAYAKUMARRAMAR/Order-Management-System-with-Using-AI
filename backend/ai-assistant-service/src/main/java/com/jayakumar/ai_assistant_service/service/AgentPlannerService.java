package com.jayakumar.ai_assistant_service.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.jayakumar.ai_assistant_service.client.OllamaClient;
import com.jayakumar.ai_assistant_service.dto.OllamaChatResponse;
import com.jayakumar.ai_assistant_service.dto.OllamaMessage;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.stereotype.Service;

import tools.jackson.databind.ObjectMapper;

@Service
public class AgentPlannerService {

    private static final Set<String> ALLOWED_TOOLS = Set.of(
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

    private final McpToolExecutionService mcpToolExecutionService;
    private final OllamaClient ollamaClient;
    private final AgentToolPlanParser planParser;
    private final ObjectMapper objectMapper;

    public AgentPlannerService(
            McpToolExecutionService mcpToolExecutionService,
            OllamaClient ollamaClient,
            AgentToolPlanParser planParser,
            ObjectMapper objectMapper) {
        this.mcpToolExecutionService = mcpToolExecutionService;
        this.ollamaClient = ollamaClient;
        this.planParser = planParser;
        this.objectMapper = objectMapper;
    }

    public List<AgentToolPlanParser.ToolCall> plan(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            throw new IllegalArgumentException("User message is required.");
        }

        List<McpSchema.Tool> availableTools =
                mcpToolExecutionService.listAvailableTools();

        List<Map<String, Object>> toolDefinitions = new ArrayList<>();

        for (McpSchema.Tool tool : availableTools) {
            if (!ALLOWED_TOOLS.contains(tool.name())) {
                continue;
            }

            Map<String, Object> definition = new LinkedHashMap<>();
            definition.put("name", tool.name());
            definition.put("description", tool.description());
            definition.put("inputSchema", tool.inputSchema());
            toolDefinitions.add(definition);
        }

        if (toolDefinitions.isEmpty()) {
            return List.of();
        }

        String definitionsJson =
                objectMapper.writeValueAsString(toolDefinitions);

        String systemPrompt = """
                You are a read-only MCP tool planning agent for an Order Management System.

                Select tools only when external customer, order, product or inventory
                information is required to answer the user's request.

                Available tools and their exact input schemas:
                %s

                Rules:
                1. Select only tools listed above.
                2. Use the exact tool name and argument names from the schemas.
                3. Select all distinct tools needed to satisfy every part of the user request.
                4. If the user asks for their profile AND their orders, select BOTH
                   get_my_profile AND get_my_orders.
                5. If the user asks for their profile, select get_my_profile.
                6. If the user asks to list or show their orders, select get_my_orders.
                7. Do not omit a requested information category just because another
                   selected tool can answer a different part of the request.
                8. Select no more than 3 tool calls.
                9. Never invent IDs or arguments.
                10. Never provide customerId or customer_id. Customer identity
                    comes from authenticated server context.
                11. Do not select write, update, delete, cancel or payment actions.
                12. If the request does not need an MCP tool, return an empty array.
                13. Return only valid JSON. No Markdown or explanations.

                Required JSON format:
                {"toolCalls":[{"toolName":"exact_tool_name","arguments":{}}]}

                If no tool is needed:
                {"toolCalls":[]}
                """.formatted(definitionsJson);

        OllamaChatResponse response = ollamaClient.chat(List.of(
                new OllamaMessage("system", systemPrompt),
                new OllamaMessage("user", userMessage)));

        if (response == null
                || response.message() == null
                || response.message().content() == null) {
            throw new IllegalStateException("Agent planner returned an empty response.");
        }

        return planParser.parse(response.message().content());
    }
}
