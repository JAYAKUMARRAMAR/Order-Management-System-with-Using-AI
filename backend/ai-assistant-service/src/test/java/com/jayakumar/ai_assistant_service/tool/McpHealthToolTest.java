package com.jayakumar.ai_assistant_service.tool;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;

class McpHealthToolTest {

    private final McpHealthTool tool = new McpHealthTool();

    @Test
    void returnsExpectedOperationalStatus() {
        String response = tool.mcpHealth();

        assertNotNull(response);
        assertFalse(response.isBlank());
        assertTrue(response.contains("oms-ai-assistant-mcp-server"));
        assertTrue(response.contains("UP"));
        assertTrue(response.contains("STATELESS"));
        assertTrue(response.contains("SYNC"));
        assertTrue(response.contains("MCP server tool registration and invocation only"));
    }

    @Test
    void registersAsMcpHealthTool() throws NoSuchMethodException {
        Method method = McpHealthTool.class.getMethod("mcpHealth");
        McpTool annotation = method.getAnnotation(McpTool.class);

        assertNotNull(annotation);
        assertTrue(annotation.name().equals("mcp_health"));
        assertTrue(annotation.description().contains("basic operational status"));
        McpTool.McpAnnotations annotations = annotation.annotations();
        assertTrue(annotations.readOnlyHint());
        assertFalse(annotations.destructiveHint());
        assertTrue(annotations.idempotentHint());
        assertFalse(annotations.openWorldHint());
    }
}
