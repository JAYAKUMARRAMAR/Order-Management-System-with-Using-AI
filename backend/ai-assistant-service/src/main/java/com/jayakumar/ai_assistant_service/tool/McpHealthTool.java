package com.jayakumar.ai_assistant_service.tool;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

@Component
public class McpHealthTool {

    private static final String RESPONSE =
            "Service: oms-ai-assistant-mcp-server | Status: UP "
                    + "| Protocol: STATELESS | Server type: SYNC "
                    + "| Scope: MCP server tool registration and invocation only";

    @McpTool(
            name = "mcp_health",
            description = "Returns the basic operational status of the Order Management AI MCP Server.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public String mcpHealth() {
        return RESPONSE;
    }
}
