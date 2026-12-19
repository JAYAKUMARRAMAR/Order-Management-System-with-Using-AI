package com.jayakumar.ai_assistant_service.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
public class AgentToolPlanParser {

    private static final int MAX_TOOL_CALLS = 3;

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

    private static final TypeReference<Map<String, Object>> MAP_TYPE =
            new TypeReference<>() {};

    private final ObjectMapper objectMapper;

    public AgentToolPlanParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<ToolCall> parse(String response) {
        if (response == null || response.isBlank()) {
            throw new IllegalArgumentException("Agent plan is empty.");
        }

        // Ollama may return [] when no MCP tools are required.
        if ("[]".equals(response.trim())) {
            return List.of();
        }

        try {
            Map<String, Object> plan =
                    objectMapper.readValue(response, MAP_TYPE);

            if (plan == null || !(plan.get("toolCalls") instanceof List<?> calls)) {
                throw new IllegalArgumentException(
                        "Agent plan must contain a toolCalls array.");
            }

            if (calls.size() > MAX_TOOL_CALLS) {
                throw new IllegalArgumentException(
                        "Agent plan exceeds the maximum of 3 tool calls.");
            }

            List<ToolCall> result = new ArrayList<>();

            for (Object item : calls) {
                if (!(item instanceof Map<?, ?> call)) {
                    throw new IllegalArgumentException(
                            "Invalid tool call in agent plan.");
                }

                Object nameValue = call.get("toolName");
                Object argumentsValue = call.get("arguments");

                if (!(nameValue instanceof String toolName)
                        || !ALLOWED_TOOLS.contains(toolName)) {
                    throw new IllegalArgumentException(
                            "Agent selected an unsupported tool.");
                }

                if (!(argumentsValue instanceof Map<?, ?> rawArguments)) {
                    throw new IllegalArgumentException(
                            "Tool arguments must be a JSON object.");
                }

                Map<String, Object> arguments = new LinkedHashMap<>();

                for (Map.Entry<?, ?> entry : rawArguments.entrySet()) {
                    if (!(entry.getKey() instanceof String key)) {
                        throw new IllegalArgumentException(
                                "Invalid tool argument name.");
                    }

                    if (key.equalsIgnoreCase("customerId")
                            || key.equalsIgnoreCase("customer_id")) {
                        throw new IllegalArgumentException(
                                "Customer identity cannot be supplied by the agent.");
                    }

                    arguments.put(key, entry.getValue());
                }

                result.add(new ToolCall(
                        toolName,
                        Collections.unmodifiableMap(arguments)));
            }

            return List.copyOf(result);

        } catch (JacksonException exception) {
            throw new IllegalArgumentException(
                    "Agent returned an invalid JSON plan.", exception);
        }
    }

    public record ToolCall(
            String toolName,
            Map<String, Object> arguments) {
    }
}
